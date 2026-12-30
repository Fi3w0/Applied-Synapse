package com.fiw.synapse.fabric.client.model;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Set;
import java.util.function.Function;
import java.util.function.Supplier;

import org.jetbrains.annotations.Nullable;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.mojang.datafixers.util.Pair;
import com.mojang.math.Matrix4f;
import com.mojang.math.Vector3f;
import com.mojang.math.Vector4f;

import net.fabricmc.fabric.api.renderer.v1.RendererAccess;
import net.fabricmc.fabric.api.renderer.v1.mesh.Mesh;
import net.fabricmc.fabric.api.renderer.v1.mesh.QuadEmitter;
import net.fabricmc.fabric.api.renderer.v1.model.FabricBakedModel;
import net.fabricmc.fabric.api.renderer.v1.render.RenderContext;

import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.block.model.BlockElement;
import net.minecraft.client.renderer.block.model.BlockModel;
import net.minecraft.client.renderer.block.model.ItemOverrides;
import net.minecraft.client.renderer.block.model.ItemTransforms;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.Material;
import net.minecraft.client.resources.model.ModelBakery;
import net.minecraft.client.resources.model.ModelState;
import net.minecraft.client.resources.model.UnbakedModel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.state.BlockState;

/** The ring, whose segments are turned at any angle. A vanilla model file accepts only a few, about one axis. */
record RingModel(BlockModel model, List<Matrix4f> turns) implements UnbakedModel {
	static RingModel read(JsonObject json) {
		JsonObject plain = json.deepCopy();
		plain.remove("loader");
		JsonArray segments = plain.remove("segments").getAsJsonArray();
		List<Matrix4f> turns = new ArrayList<>();
		for (var value : segments) {
			JsonObject segment = value.getAsJsonObject();
			turns.add(segment.has("rotation") ? turn(segment.remove("rotation").getAsJsonObject()) : null);
		}
		plain.add("elements", segments);
		return new RingModel(BlockModel.fromString(plain.toString()), turns);
	}

	private static Matrix4f turn(JsonObject rotation) {
		var origin = rotation.getAsJsonArray("origin");
		float x = origin.get(0).getAsFloat() / 16;
		float y = origin.get(1).getAsFloat() / 16;
		float z = origin.get(2).getAsFloat() / 16;
		Matrix4f turn = Matrix4f.createTranslateMatrix(x, y, z);
		turn.multiply(Vector3f.ZP.rotation(angle(rotation, "z")));
		turn.multiply(Vector3f.YP.rotation(angle(rotation, "y")));
		turn.multiply(Vector3f.XP.rotation(angle(rotation, "x")));
		turn.multiplyWithTranslation(-x, -y, -z);
		return turn;
	}

	private static float angle(JsonObject rotation, String axis) {
		return (float) Math.toRadians(rotation.get(axis).getAsDouble());
	}

	@Override
	public Collection<ResourceLocation> getDependencies() {
		return model.getDependencies();
	}

	@Override
	public Collection<Material> getMaterials(Function<ResourceLocation, UnbakedModel> models, Set<Pair<String, String>> missing) {
		return model.getMaterials(models, missing);
	}

	@Override
	public BakedModel bake(ModelBakery baker, Function<Material, TextureAtlasSprite> textures, ModelState state,
			ResourceLocation id) {
		var renderer = RendererAccess.INSTANCE.getRenderer();
		var material = renderer.materialFinder().find();
		var builder = renderer.meshBuilder();
		QuadEmitter emitter = builder.getEmitter();
		for (int i = 0; i < turns.size(); i++) {
			BlockElement segment = model.getElements().get(i);
			Matrix4f turn = turns.get(i);
			segment.faces.forEach((side, face) -> {
				var sprite = textures.apply(model.getMaterial(face.texture));
				emitter.fromVanilla(BlockModel.bakeFace(segment, face, sprite, side, state, id), material, null);
				if (turn != null) {
					turn(emitter, turn, side);
				}
				emitter.emit();
			});
		}
		return new Baked(builder.build(), textures.apply(model.getMaterial("particle")), model.getTransforms(),
				model.getGuiLight().lightLikeBlock());
	}

	private static void turn(QuadEmitter quad, Matrix4f turn, Direction side) {
		Vector4f normal = new Vector4f(side.step());
		normal.set(normal.x(), normal.y(), normal.z(), 0);
		normal.transform(turn);
		for (int corner = 0; corner < 4; corner++) {
			Vector4f pos = new Vector4f(quad.x(corner), quad.y(corner), quad.z(corner), 1);
			pos.transform(turn);
			quad.pos(corner, pos.x(), pos.y(), pos.z());
			quad.normal(corner, normal.x(), normal.y(), normal.z());
		}
	}

	private record Baked(Mesh mesh, TextureAtlasSprite particle, ItemTransforms transforms, boolean blockLight)
			implements BakedModel, FabricBakedModel {
		@Override
		public boolean isVanillaAdapter() {
			return false;
		}

		@Override
		public void emitBlockQuads(BlockAndTintGetter level, BlockState state, BlockPos pos, Supplier<RandomSource> random,
				RenderContext context) {
			context.meshConsumer().accept(mesh);
		}

		@Override
		public void emitItemQuads(ItemStack stack, Supplier<RandomSource> random, RenderContext context) {
			context.meshConsumer().accept(mesh);
		}

		@Override
		public List<BakedQuad> getQuads(@Nullable BlockState state, @Nullable Direction side, RandomSource random) {
			return List.of();
		}

		@Override
		public boolean useAmbientOcclusion() {
			return false;
		}

		@Override
		public boolean isGui3d() {
			return true;
		}

		@Override
		public boolean usesBlockLight() {
			return blockLight;
		}

		@Override
		public boolean isCustomRenderer() {
			return false;
		}

		@Override
		public TextureAtlasSprite getParticleIcon() {
			return particle;
		}

		@Override
		public ItemTransforms getTransforms() {
			return transforms;
		}

		@Override
		public ItemOverrides getOverrides() {
			return ItemOverrides.EMPTY;
		}
	}
}
