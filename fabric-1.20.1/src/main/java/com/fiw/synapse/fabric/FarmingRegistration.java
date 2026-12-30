package com.fiw.synapse.fabric;

import java.io.Reader;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Supplier;

import com.fiw.synapse.AppliedSynapse;
import com.fiw.synapse.card.DescribedCard;
import com.fiw.synapse.farming.CropOverride;
import com.fiw.synapse.farming.FarmingContent;
import com.fiw.synapse.farming.HarvestPlaneMenu;
import com.fiw.synapse.farming.HarvestPlanePart;
import com.fiw.synapse.machine.SynapseMenuBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;

import net.fabricmc.fabric.api.event.lifecycle.v1.CommonLifecycleEvents;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.resource.IdentifiableResourceReloadListener;
import net.fabricmc.fabric.api.resource.ResourceManagerHelper;

import net.minecraft.server.packs.PackType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimplePreparableReloadListener;
import net.minecraft.util.GsonHelper;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;

import net.minecraft.tags.TagKey;
import net.minecraft.core.registries.Registries;

import appeng.api.upgrades.Upgrades;
import appeng.core.definitions.AEItems;

/** Registry entries, upgrades and reloadable crop override map of the farming parts. */
public final class FarmingRegistration {
	private static final ResourceLocation OVERRIDE_FILE = AppliedSynapse.id("data_maps/block/crop_override.json");
	private static volatile Map<Block, CropOverride> cropOverrides = Map.of();
	/** As the data packs have them. */
	private static Map<String, CropOverride> read = Map.of();

	static void register() {
		var plane = Registers.part("harvesting_plane", HarvestPlanePart.class, ModelledHarvestPlanePart::new);
		FarmingContent.plane = plane::get;
		FarmingContent.treeFellerModule = card("tree_feller_module");
		FarmingContent.cropHarvesterModule = card("crop_harvester_module");
		FarmingContent.rangeCard = card("range_card");
		FarmingContent.replantModule = card("replant_module");
		FarmingContent.menu = Registers.MENUS.register("harvesting_plane", () -> SynapseMenuBuilder
				.create(HarvestPlaneMenu::new, HarvestPlanePart.class)
				.withMenuTitle(part -> part.getName())
				.buildUnregistered(AppliedSynapse.id("harvesting_plane")));
		FarmingContent.cropOverride = state -> cropOverrides.get(state.getBlock());
		FarmingContent.permission = (level, pos, state, player) -> PlayerBlockBreakEvents.BEFORE.invoker()
				.beforeBlockBreak(level, player, pos, state, level.getBlockEntity(pos));
		ResourceManagerHelper.get(PackType.SERVER_DATA).registerReloadListener(new CropOverrideLoader());
		CommonLifecycleEvents.TAGS_LOADED.register((registries, client) -> {
			if (!client) {
				resolveOverrides();
			}
		});
		upgrades();
	}

	/** Blocks by id or by {@code #tag}, whose blocks are known only once the tags are there. */
	private static void resolveOverrides() {
		Map<Block, CropOverride> resolved = new HashMap<>();
		read.forEach((blocks, override) -> {
			ResourceLocation id = ResourceLocation.tryParse(blocks.startsWith("#") ? blocks.substring(1) : blocks);
			if (id == null) {
				AppliedSynapse.LOGGER.warn("Not a block or tag in the crop overrides: {}", blocks);
			} else if (blocks.startsWith("#")) {
				BuiltInRegistries.BLOCK.getTagOrEmpty(TagKey.create(Registries.BLOCK, id))
						.forEach(block -> resolved.put(block.value(), override));
			} else {
				BuiltInRegistries.BLOCK.getOptional(id).ifPresent(block -> resolved.put(block, override));
			}
		});
		cropOverrides = Map.copyOf(resolved);
		reportUselessOverrides();
	}

	/** A wrong property name is no error for the game: the crop would just never be harvested. */
	public static void reportUselessOverrides() {
		cropOverrides.forEach((block, override) -> {
			if (!override.canMature(block)) {
				ResourceLocation id = BuiltInRegistries.BLOCK.getKey(block);
				AppliedSynapse.LOGGER.warn("Crop override of {} never matches, so it is not harvested: it has no"
						+ " property \"{}\" that reaches {}. Its properties: {}", id, override.property(),
						override.min(), block.getStateDefinition().getProperties());
			}
		});
	}

	private static Supplier<Item> card(String name) {
		return Registers.item(name, DescribedCard::new);
	}

	private static void upgrades() {
		var plane = FarmingContent.plane.get();
		Upgrades.add(FarmingContent.treeFellerModule.get(), plane, 1);
		Upgrades.add(FarmingContent.cropHarvesterModule.get(), plane, 1);
		Upgrades.add(FarmingContent.replantModule.get(), plane, 1);
		Upgrades.add(AEItems.SPEED_CARD, plane, 4);
		Upgrades.add(FarmingContent.rangeCard.get(), plane, 4);
	}

	private static final class CropOverrideLoader
			extends SimplePreparableReloadListener<Map<String, CropOverride>>
			implements IdentifiableResourceReloadListener {
		@Override
		public ResourceLocation getFabricId() {
			return AppliedSynapse.id("crop_overrides");
		}

		@Override
		protected Map<String, CropOverride> prepare(ResourceManager manager, ProfilerFiller profiler) {
			Map<String, CropOverride> merged = new LinkedHashMap<>();
			for (Resource resource : manager.getResourceStack(OVERRIDE_FILE)) {
				try (Reader reader = resource.openAsReader()) {
					JsonElement root = JsonParser.parseReader(reader);
					if (!root.isJsonObject()) {
						continue;
					}
					JsonObject obj = root.getAsJsonObject();
					if (GsonHelper.getAsBoolean(obj, "replace", false)) {
						merged.clear();
					}
					if (!obj.has("values") || !obj.get("values").isJsonObject()) {
						continue;
					}
					JsonObject values = obj.getAsJsonObject("values");
					for (var entry : values.entrySet()) {
						String blocks = entry.getKey();
						CropOverride.CODEC.parse(JsonOps.INSTANCE, entry.getValue())
								.resultOrPartial(err -> AppliedSynapse.LOGGER
										.warn("Invalid crop override for {}: {}", blocks, err))
								.ifPresent(override -> merged.put(blocks, override));
					}
				} catch (Exception e) {
					AppliedSynapse.LOGGER.warn("Failed to read crop override data {}: {}", OVERRIDE_FILE,
							e.getMessage());
				}
			}
			return merged;
		}

		@Override
		protected void apply(Map<String, CropOverride> prepared, ResourceManager manager,
				ProfilerFiller profiler) {
			read = prepared;
		}
	}

	private FarmingRegistration() {
	}
}
