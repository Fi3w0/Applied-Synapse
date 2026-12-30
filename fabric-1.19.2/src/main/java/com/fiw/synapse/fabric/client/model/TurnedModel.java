package com.fiw.synapse.fabric.client.model;

import java.util.ArrayList;
import java.util.Collection;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;

import org.jetbrains.annotations.Nullable;

import com.google.gson.JsonObject;
import com.mojang.datafixers.util.Pair;
import com.mojang.math.Matrix4f;
import com.mojang.math.Quaternion;
import com.mojang.math.Transformation;
import com.mojang.math.Vector4f;

import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.block.model.FaceBakery;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.Material;
import net.minecraft.client.resources.model.ModelBakery;
import net.minecraft.client.resources.model.ModelState;
import net.minecraft.client.resources.model.SimpleBakedModel;
import net.minecraft.client.resources.model.UnbakedModel;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.GsonHelper;
import net.minecraft.util.RandomSource;

/** Another model turned about the middle of its block, for the files with a "transform", which Forge reads itself. */
record TurnedModel(ResourceLocation parent, Transformation turn) implements UnbakedModel {
	static TurnedModel read(JsonObject json) {
		JsonObject turn = json.getAsJsonObject("transform").getAsJsonObject("rotation");
		return new TurnedModel(new ResourceLocation(GsonHelper.getAsString(json, "parent")), new Transformation(null,
				Quaternion.fromXYZ(angle(turn, "x"), angle(turn, "y"), angle(turn, "z")), null, null));
	}

	private static float angle(JsonObject turn, String axis) {
		return (float) Math.toRadians(GsonHelper.getAsFloat(turn, axis, 0));
	}

	@Override
	public Collection<ResourceLocation> getDependencies() {
		return List.of(parent);
	}

	@Override
	public Collection<Material> getMaterials(Function<ResourceLocation, UnbakedModel> models, Set<Pair<String, String>> missing) {
		return models.apply(parent).getMaterials(models, missing);
	}

	/** Turned once baked: the baker itself pushes every face back to straight corners. */
	@Nullable
	@Override
	public BakedModel bake(ModelBakery baker, Function<Material, TextureAtlasSprite> sprites, ModelState state,
			ResourceLocation id) {
		BakedModel model = baker.bake(parent, state);
		if (model == null) {
			return null;
		}
		Matrix4f back = new Matrix4f(state.getRotation().getMatrix());
		back.invert();
		Matrix4f whole = Matrix4f.createTranslateMatrix(0.5F, 0.5F, 0.5F);
		whole.multiply(state.getRotation().getMatrix());
		whole.multiply(turn.getMatrix());
		whole.multiply(back);
		whole.multiplyWithTranslation(-0.5F, -0.5F, -0.5F);
		RandomSource random = RandomSource.create(0);
		List<BakedQuad> quads = new ArrayList<>();
		Map<Direction, List<BakedQuad>> hidden = new EnumMap<>(Direction.class);
		model.getQuads(null, null, random).forEach(quad -> quads.add(turned(quad, whole)));
		for (Direction side : Direction.values()) {
			hidden.put(side, List.of());
			model.getQuads(null, side, random).forEach(quad -> quads.add(turned(quad, whole)));
		}
		return new SimpleBakedModel(quads, hidden, model.useAmbientOcclusion(), model.usesBlockLight(), model.isGui3d(),
				model.getParticleIcon(), model.getTransforms(), model.getOverrides());
	}

	private static BakedQuad turned(BakedQuad quad, Matrix4f whole) {
		int[] vertices = quad.getVertices().clone();
		Vector4f corner = new Vector4f();
		for (int i = 0; i < vertices.length; i += vertices.length / 4) {
			corner.set(Float.intBitsToFloat(vertices[i]), Float.intBitsToFloat(vertices[i + 1]),
					Float.intBitsToFloat(vertices[i + 2]), 1);
			corner.transform(whole);
			vertices[i] = Float.floatToRawIntBits(corner.x());
			vertices[i + 1] = Float.floatToRawIntBits(corner.y());
			vertices[i + 2] = Float.floatToRawIntBits(corner.z());
		}
		return GlowingQuad.moved(quad, vertices, FaceBakery.calculateFacing(vertices));
	}
}
