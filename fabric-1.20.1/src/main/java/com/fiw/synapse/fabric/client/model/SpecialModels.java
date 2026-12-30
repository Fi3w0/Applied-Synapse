package com.fiw.synapse.fabric.client.model;

import java.io.IOException;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

import org.jetbrains.annotations.Nullable;

import com.fiw.synapse.AppliedSynapse;
import com.fiw.synapse.client.ring.RingHandLayer;
import com.fiw.synapse.fabric.client.MachineModels;
import com.google.gson.JsonObject;

import net.fabricmc.fabric.api.client.model.loading.v1.ModelLoadingPlugin;
import net.fabricmc.fabric.api.client.model.loading.v1.PreparableModelLoadingPlugin;

import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.client.resources.model.SimpleBakedModel;
import net.minecraft.client.resources.model.UnbakedModel;
import net.minecraft.resources.FileToIdConverter;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.util.GsonHelper;

import appeng.parts.automation.PlaneModel;

/**
 * The model files that name a loader or turn their parent. Forge reads both by itself; Fabric asks us for a model
 * by its id, so the files are read here first.
 */
public final class SpecialModels {
	private static final FileToIdConverter FILES = FileToIdConverter.json("models");

	public static void register() {
		PreparableModelLoadingPlugin.register((manager, executor) -> CompletableFuture
				.supplyAsync(() -> read(manager), executor), SpecialModels::plug);
	}

	private static Map<ResourceLocation, JsonObject> read(ResourceManager manager) {
		Map<ResourceLocation, JsonObject> special = new HashMap<>();
		FILES.listMatchingResources(manager).forEach((file, resource) -> {
			if (!file.getNamespace().equals(AppliedSynapse.MOD_ID)) {
				return;
			}
			try (var reader = resource.openAsReader()) {
				JsonObject json = GsonHelper.parse(reader);
				if (json.has("loader") || json.has("transform")) {
					special.put(FILES.fileToId(file), json);
				}
			} catch (IOException | RuntimeException e) {
				AppliedSynapse.LOGGER.warn("Cannot read the model {}: {}", file, e.toString());
			}
		});
		return special;
	}

	private static void plug(Map<ResourceLocation, JsonObject> special, ModelLoadingPlugin.Context context) {
		context.addModels(MachineModels.parts());
		context.addModels(RingHandLayer.PLAIN, RingHandLayer.LIT, SpinningItemModel.GEAR);
		context.resolveModel().register(asked -> model(special.get(asked.id())));
		var wrench = new ModelResourceLocation(AppliedSynapse.id("synapse_wrench"), "inventory");
		context.modifyModelAfterBake().register((model, baked) -> model != null && wrench.equals(baked.id())
				? new SpinningItemModel(model, baked.baker().bake(SpinningItemModel.GEAR, baked.settings())) : model);
		context.modifyModelAfterBake().register((model, baked) -> model instanceof SimpleBakedModel
				&& baked.id().getNamespace().equals(AppliedSynapse.MOD_ID) && baked.id().getPath().startsWith("block/")
				? GlowingModel.of(model) : model);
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
