package com.fiw.synapse.neoforge;

import java.util.function.Supplier;

import com.fiw.synapse.AppliedSynapse;
import com.fiw.synapse.card.DescribedCard;
import com.fiw.synapse.farming.CropOverride;
import com.fiw.synapse.farming.FarmingContent;
import com.fiw.synapse.farming.HarvestPlaneMenu;
import com.fiw.synapse.farming.HarvestPlanePart;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;

import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.block.BreakBlockEvent;
import net.neoforged.neoforge.registries.datamaps.DataMapType;
import net.neoforged.neoforge.registries.datamaps.DataMapsUpdatedEvent;
import net.neoforged.neoforge.registries.datamaps.RegisterDataMapTypesEvent;

import appeng.api.upgrades.Upgrades;
import appeng.core.definitions.AEItems;
import appeng.menu.implementations.MenuTypeBuilder;

/** Registry entries, upgrades and data map of the farming parts. */
final class FarmingRegistration {
	/** data/applied_synapse/data_maps/block/crop_override.json, reloaded with /reload. */
	private static final DataMapType<Block, CropOverride> CROP_OVERRIDES = DataMapType
			.builder(AppliedSynapse.id("crop_override"), Registries.BLOCK, CropOverride.CODEC).build();

	static void register(IEventBus bus) {
		var plane = Registers.part("harvesting_plane", HarvestPlanePart.class, ModelledHarvestPlanePart::new);
		FarmingContent.plane = plane::get;
		FarmingContent.treeFellerModule = card("tree_feller_module");
		FarmingContent.cropHarvesterModule = card("crop_harvester_module");
		FarmingContent.rangeCard = card("range_card");
		FarmingContent.replantModule = card("replant_module");
		FarmingContent.menu = Registers.MENUS.register("harvesting_plane", () -> MenuTypeBuilder
				.create(HarvestPlaneMenu::new, HarvestPlanePart.class)
				.withMenuTitle(part -> part.getName())
				.buildUnregistered(AppliedSynapse.id("harvesting_plane")));
		FarmingContent.cropOverride = state -> state.getBlock().builtInRegistryHolder().getData(CROP_OVERRIDES);
		FarmingContent.permission = (level, pos, state, player) -> !NeoForge.EVENT_BUS
				.post(new BreakBlockEvent(level, pos, state, player)).isCanceled();

		bus.addListener(RegisterDataMapTypesEvent.class, event -> event.register(CROP_OVERRIDES));
		NeoForge.EVENT_BUS.addListener(DataMapsUpdatedEvent.class, event -> {
			if (event.getCause() == DataMapsUpdatedEvent.UpdateCause.SERVER_RELOAD) {
				event.ifRegistry(Registries.BLOCK, FarmingRegistration::reportUselessOverrides);
			}
		});
		bus.addListener(FMLCommonSetupEvent.class, event -> event.enqueueWork(FarmingRegistration::upgrades));
	}

	/** A wrong property name is no error for the game: the crop would just never be harvested. */
	private static void reportUselessOverrides(Registry<Block> blocks) {
		blocks.getDataMap(CROP_OVERRIDES).forEach((key, override) -> {
			Block block = blocks.getValue(key);
			if (block != null && !override.canMature(block)) {
				AppliedSynapse.LOGGER.warn("Crop override of {} never matches, so it is not harvested: it has no"
						+ " property \"{}\" that reaches {}. Its properties: {}", key.identifier(), override.property(),
						override.min(), block.getStateDefinition().getProperties());
			}
		});
	}

	private static Supplier<Item> card(String name) {
		return Registers.ITEMS.registerItem(name, DescribedCard::new);
	}

	private static void upgrades() {
		var plane = FarmingContent.plane.get();
		Upgrades.add(FarmingContent.treeFellerModule.get(), plane, 1);
		Upgrades.add(FarmingContent.cropHarvesterModule.get(), plane, 1);
		Upgrades.add(FarmingContent.replantModule.get(), plane, 1);
		Upgrades.add(AEItems.SPEED_CARD, plane, 4);
		Upgrades.add(FarmingContent.rangeCard.get(), plane, 4);
	}

	private FarmingRegistration() {
	}
}
