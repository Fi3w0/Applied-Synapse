package com.fiw.synapse.forge.client;

import java.util.function.Function;

import com.fiw.synapse.AppliedSynapse;
import com.google.gson.JsonDeserializationContext;
import com.google.gson.JsonObject;

import net.minecraft.client.renderer.block.model.ItemOverrides;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.Material;
import net.minecraft.client.resources.model.ModelBaker;
import net.minecraft.client.resources.model.ModelState;
import net.minecraft.resources.ResourceLocation;

import net.minecraftforge.client.event.ModelEvent;
import net.minecraftforge.client.model.geometry.IGeometryBakingContext;
import net.minecraftforge.client.model.geometry.IGeometryLoader;
import net.minecraftforge.client.model.geometry.IUnbakedGeometry;

import appeng.parts.automation.PlaneModel;

/** Loads AE2's connected plane model for our own namespace; AE2's built-in hook only accepts ae2:. */
final class PlaneGeometry implements IUnbakedGeometry<PlaneGeometry> {
	private final PlaneModel delegate;

	static void register(ModelEvent.RegisterGeometryLoaders event) {
		event.register("plane", (IGeometryLoader<PlaneGeometry>) PlaneGeometry::new);
	}

	private PlaneGeometry(JsonObject json, JsonDeserializationContext context) {
		this.delegate = new PlaneModel(
				new ResourceLocation(json.get("front").getAsString()),
				new ResourceLocation(json.get("sides").getAsString()),
				new ResourceLocation(json.get("back").getAsString()));
	}

	@Override
	public BakedModel bake(IGeometryBakingContext context, ModelBaker baker,
			Function<Material, TextureAtlasSprite> spriteGetter, ModelState modelState, ItemOverrides overrides,
			ResourceLocation location) {
		return delegate.bake(baker, spriteGetter, modelState, location);
	}
}
