package com.fiw.synapse.forge.client.ring;

import net.minecraft.resources.ResourceLocation;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;

import org.joml.Matrix4f;
import org.joml.Vector3f;

import com.fiw.synapse.AppliedSynapse;
import com.google.gson.JsonDeserializationContext;
import com.google.gson.JsonObject;
import com.mojang.math.Transformation;

import net.minecraft.client.renderer.block.model.BlockElement;
import net.minecraft.client.renderer.block.model.BlockModel;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.Material;
import net.minecraft.client.resources.model.ModelBaker;
import net.minecraft.client.resources.model.ModelState;

import net.minecraftforge.client.event.ModelEvent;
import net.minecraftforge.client.model.IModelBuilder;
import net.minecraftforge.client.model.geometry.IGeometryBakingContext;
import net.minecraftforge.client.model.geometry.IGeometryLoader;
import net.minecraftforge.client.model.geometry.SimpleUnbakedGeometry;
import net.minecraftforge.client.model.geometry.UnbakedGeometryHelper;

/** Bake the ring's arbitrary rotations after the vanilla faces. This version accepts only a few single-axis angles. */
final class RingGeometry extends SimpleUnbakedGeometry<RingGeometry> {
	private record Segment(BlockElement element, Transformation rotation) {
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
						origin.get(2).getAsFloat()).div(16);
				var matrix = new Matrix4f().translate(pivot).rotateZYX(angle(rotation, "z"),
						angle(rotation, "y"), angle(rotation, "x")).translate(pivot.negate());
				transform = new Transformation(matrix);
			}
			segments.add(new Segment(context.deserialize(part, BlockElement.class), transform));
		}
	}

	private static float angle(JsonObject rotation, String axis) {
		return (float) Math.toRadians(rotation.get(axis).getAsDouble());
	}

	@Override
	protected void addQuads(IGeometryBakingContext context, IModelBuilder<?> builder, ModelBaker baker,
			Function<Material, TextureAtlasSprite> textures, ModelState state,
			ResourceLocation location) {
		for (var segment : segments) {
			var turn = UnbakedGeometryHelper.applyRootTransform(state, segment.rotation());
			segment.element().faces.forEach((side, face) -> {
				var sprite = textures.apply(context.getMaterial(face.texture));
				var quad = BlockModel.bakeFace(segment.element(), face, sprite, side, state, location);
				turn.processInPlace(quad);
				builder.addUnculledFace(quad);
			});
		}
	}
}
