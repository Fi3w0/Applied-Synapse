package com.fiw.synapse.fabric.client.model;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.function.Function;
import java.util.function.Supplier;

import net.fabricmc.fabric.api.renderer.v1.model.ForwardingBakedModel;
import net.fabricmc.fabric.api.renderer.v1.render.RenderContext;

import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.block.model.ItemTransforms;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.Material;
import net.minecraft.client.resources.model.ModelBaker;
import net.minecraft.client.resources.model.ModelState;
import net.minecraft.client.resources.model.UnbakedModel;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;

/**
 * An item made of other models: all of them at once, held as {@code main} is, or {@code main} in the world and
 * the other one in a slot.
 */
record LayeredModel(ResourceLocation main, List<ResourceLocation> others, boolean otherInGui) implements UnbakedModel {
	@Override
	public Collection<ResourceLocation> getDependencies() {
		List<ResourceLocation> all = new ArrayList<>(others);
		all.add(main);
		return all;
	}

	@Override
	public void resolveParents(Function<ResourceLocation, UnbakedModel> models) {
		getDependencies().forEach(id -> models.apply(id).resolveParents(models));
	}

	@Override
	public BakedModel bake(ModelBaker baker, Function<Material, TextureAtlasSprite> textures, ModelState state,
			ResourceLocation id) {
		BakedModel held = baker.bake(main, state);
		List<BakedModel> baked = others.stream().map(other -> baker.bake(other, state)).toList();
		return otherInGui ? new InGui(held, baked.get(0)) : new Together(held, baked);
	}

	private static final class Together extends ForwardingBakedModel {
		private final List<BakedModel> layers;

		private Together(BakedModel main, List<BakedModel> layers) {
			this.wrapped = main;
			this.layers = layers;
		}

		@Override
		public List<BakedQuad> getQuads(BlockState state, Direction side, RandomSource random) {
			List<BakedQuad> all = new ArrayList<>();
			layers.forEach(layer -> all.addAll(layer.getQuads(state, side, random)));
			return all;
		}
	}

	private static final class InGui extends ForwardingBakedModel {
		private final BakedModel gui;
		private final ItemTransforms transforms;

		private InGui(BakedModel held, BakedModel gui) {
			this.wrapped = held;
			this.gui = gui;
			ItemTransforms own = held.getTransforms();
			this.transforms = new ItemTransforms(own.thirdPersonLeftHand, own.thirdPersonRightHand, own.firstPersonLeftHand,
					own.firstPersonRightHand, own.head, gui.getTransforms().gui, own.ground, own.fixed);
		}

		@Override
		public boolean isVanillaAdapter() {
			return false;
		}

		@Override
		public ItemTransforms getTransforms() {
			return transforms;
		}

		@Override
		public boolean usesBlockLight() {
			return false;
		}

		@Override
		public void emitItemQuads(ItemStack stack, Supplier<RandomSource> random, RenderContext context) {
			(context.itemTransformationMode() == ItemDisplayContext.GUI ? gui : wrapped).emitItemQuads(stack, random, context);
		}
	}
}
