package com.fiw.synapse.fabric.client.model;

import java.io.IOException;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.jetbrains.annotations.Nullable;

import com.fiw.synapse.AppliedSynapse;
import com.fiw.synapse.client.compat.ExtraModels;
import com.fiw.synapse.client.ring.RingHandLayer;
import com.fiw.synapse.fabric.client.MachineModels;
import com.google.gson.JsonObject;

import net.fabricmc.fabric.api.client.model.BakedModelManagerHelper;
import net.fabricmc.fabric.api.client.model.ModelLoadingRegistry;

import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.ModelBakery;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.client.resources.model.ModelState;
import net.minecraft.client.resources.model.SimpleBakedModel;
import net.minecraft.client.resources.model.UnbakedModel;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.util.GsonHelper;

import appeng.parts.automation.PlaneModel;

/**
 * The model files that name a loader or turn their parent. Forge reads both by itself; Fabric asks us for a model
 * by its id, so the files are read here first.
 */
public final class SpecialModels {
	private static final String FOLDER = "models/";
	private static final String END = ".json";
	private static final ModelResourceLocation WRENCH = new ModelResourceLocation(AppliedSynapse.id("synapse_wrench"), "inventory");

	public static void register() {
		ModelLoadingRegistry.INSTANCE.registerModelProvider((manager, out) -> {
			MachineModels.parts().forEach(out);
			List.of(RingHandLayer.PLAIN, RingHandLayer.LIT, SpinningItemModel.GEAR).forEach(out);
		});
		ModelLoadingRegistry.INSTANCE.registerResourceProvider(manager -> {
			var special = read(manager);
			return (asked, context) -> model(special.get(asked));
		});
		ExtraModels.find = id -> BakedModelManagerHelper.getModel(Minecraft.getInstance().getModelManager(), id);
	}

	private static Map<ResourceLocation, JsonObject> read(ResourceManager manager) {
		Map<ResourceLocation, JsonObject> special = new HashMap<>();
		manager.listResources("models", file -> file.getPath().endsWith(END)).forEach((file, resource) -> {
			if (!file.getNamespace().equals(AppliedSynapse.MOD_ID)) {
				return;
			}
			try (var reader = resource.openAsReader()) {
				JsonObject json = GsonHelper.parse(reader);
				if (json.has("loader") || json.has("transform")) {
					String path = file.getPath();
					special.put(AppliedSynapse.id(path.substring(FOLDER.length(), path.length() - END.length())), json);
				}
			} catch (IOException | RuntimeException e) {
				AppliedSynapse.LOGGER.warn("Cannot read the model {}: {}", file, e.toString());
			}
		});
		return special;
	}

	/** What the game uses in place of a model it has just baked. */
	public static BakedModel baked(ModelBakery baker, ResourceLocation id, ModelState state, BakedModel model) {
		if (WRENCH.equals(id) && model != null) {
			return new SpinningItemModel(model, baker.bake(SpinningItemModel.GEAR, state));
		}
		return model instanceof SimpleBakedModel && id.getNamespace().equals(AppliedSynapse.MOD_ID)
				&& id.getPath().startsWith("block/") ? GlowingModel.of(model) : model;
	}

	@Nullable
	private static UnbakedModel model(@Nullable JsonObject json) {
		if (json == null) {
			return null;
		}
		if (!json.has("loader")) {
			return TurnedModel.read(json);
		}
		return switch (json.get("loader").getAsString()) {
			case "applied_synapse:plane" -> new PlaneModel(id(json, "front"), id(json, "sides"), id(json, "back"));
			case "applied_synapse:ring" -> RingModel.read(json);
			case "forge:composite" -> new LayeredModel(id(json, "parent"), json.getAsJsonObject("children").entrySet().stream()
					.map(child -> id(child.getValue().getAsJsonObject(), "parent")).toList(), false);
			case "forge:separate_transforms" -> new LayeredModel(id(json.getAsJsonObject("base"), "parent"),
					List.of(id(json.getAsJsonObject("perspectives").getAsJsonObject("gui"), "parent")), true);
			default -> null;
		};
	}

	private static ResourceLocation id(JsonObject json, String name) {
		return new ResourceLocation(GsonHelper.getAsString(json, name));
	}

	private SpecialModels() {
	}
}
