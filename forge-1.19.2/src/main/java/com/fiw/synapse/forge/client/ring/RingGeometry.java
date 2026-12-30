package com.fiw.synapse.forge.client.ring;

import net.minecraft.client.resources.model.UnbakedModel;
import com.mojang.datafixers.util.Pair;
import java.util.Set;
import java.util.Collection;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import net.minecraft.resources.ResourceLocation;

import com.mojang.math.Matrix4f;
import com.mojang.math.Vector3f;

import com.fiw.synapse.AppliedSynapse;
import com.google.gson.JsonDeserializationContext;
import com.google.gson.JsonObject;
import com.mojang.math.Transformation;

import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.block.model.BlockElement;
import net.minecraft.client.renderer.block.model.BlockModel;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.Material;
import net.minecraft.client.resources.model.ModelBakery;
import net.minecraft.client.resources.model.ModelState;

import net.minecraftforge.client.event.ModelEvent;
import net.minecraftforge.client.model.IModelBuilder;
import net.minecraftforge.client.model.QuadTransformers;
import net.minecraftforge.client.model.geometry.IGeometryBakingContext;
import net.minecraftforge.client.model.geometry.IGeometryLoader;
import net.minecraftforge.client.model.geometry.SimpleUnbakedGeometry;
import net.minecraftforge.client.model.geometry.UnbakedGeometryHelper;

/** Bake the ring's arbitrary rotations after the vanilla faces. This version accepts only a few single-axis angles. */
final class RingGeometry extends SimpleUnbakedGeometry<RingGeometry> {
	/** @param light the block light its faces have at least */
	private record Segment(BlockElement element, Transformation rotation, int light) {
	}

	private final List<Segment> segments = new ArrayList<>();

	static void register(ModelEvent.RegisterGeometryLoaders event) {
		event.register("ring", (IGeometryLoader<RingGeometry>) RingGeometry::new);
	}

	private RingGeometry(JsonObject model, JsonDeserializationContext context) {
		for (var value : model.getAsJsonArray("segments")) {
			var part = value.getAsJsonObject().deepCopy();
			var transform = Transformation.identity();
			if (part.has("rotation")) {
				var rotation = part.remove("rotation").getAsJsonObject();
				var origin = rotation.getAsJsonArray("origin");
				var pivot = new Vector3f(origin.get(0).getAsFloat(), origin.get(1).getAsFloat(),
						origin.get(2).getAsFloat());
				pivot.mul(1 / 16F);
				var turn = Vector3f.ZP.rotation(angle(rotation, "z"));
				turn.mul(Vector3f.YP.rotation(angle(rotation, "y")));
				turn.mul(Vector3f.XP.rotation(angle(rotation, "x")));
				var matrix = Matrix4f.createTranslateMatrix(pivot.x(), pivot.y(), pivot.z());
				matrix.multiply(turn);
				matrix.multiply(Matrix4f.createTranslateMatrix(-pivot.x(), -pivot.y(), -pivot.z()));
				transform = new Transformation(matrix);
			}
			int light = part.has("forge_data") ? part.getAsJsonObject("forge_data").get("block_light").getAsInt() : 0;
			segments.add(new Segment(context.deserialize(part, BlockElement.class), transform, light));
		}
	}

	private static float angle(JsonObject rotation, String axis) {
		return (float) Math.toRadians(rotation.get(axis).getAsDouble());
	}

	@Override
	public Collection<Material> getMaterials(IGeometryBakingContext context,
			Function<ResourceLocation, UnbakedModel> models, Set<Pair<String, String>> missing) {
		return segments.stream().flatMap(segment -> segment.element().faces.values().stream())
				.map(face -> context.getMaterial(face.texture)).distinct().toList();
	}

	@Override
	protected void addQuads(IGeometryBakingContext context, IModelBuilder<?> builder, ModelBakery baker,
			Function<Material, TextureAtlasSprite> textures, ModelState state,
			ResourceLocation location) {
		for (var segment : segments) {
			var turn = UnbakedGeometryHelper.applyRootTransform(state, segment.rotation());
			var light = QuadTransformers.applyingLightmap(LightTexture.pack(segment.light(), 0));
			segment.element().faces.forEach((side, face) -> {
				var sprite = textures.apply(context.getMaterial(face.texture));
				var quad = BlockModel.bakeFace(segment.element(), face, sprite, side, state, location);
				turn.processInPlace(quad);
				light.processInPlace(quad);
				builder.addUnculledFace(quad);
			});
		}
	}
}
