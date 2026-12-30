package com.fiw.synapse.forge.client;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.resources.ResourceLocation;

import com.fiw.synapse.AppliedSynapse;
import com.mojang.blaze3d.vertex.PoseStack;

import net.minecraft.Util;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.block.model.ItemTransforms;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;

import net.minecraftforge.client.event.ModelEvent;
import net.minecraftforge.client.model.BakedModelWrapper;
import net.minecraftforge.eventbus.api.IEventBus;

/** Turns the separate wrench gear about its axle once every four seconds. */
final class SpinningItemModel extends BakedModelWrapper<BakedModel> {
	private static final ResourceLocation GEAR = AppliedSynapse.id("item/synapse_wrench_gear");
	private final BakedModel gear;

	static void register(IEventBus bus) {
		bus.addListener((ModelEvent.RegisterAdditional event) -> event.register(GEAR));
		bus.addListener((ModelEvent.BakingCompleted event) -> {
			var models = event.getModels();
			var id = new ModelResourceLocation(AppliedSynapse.id("synapse_wrench"), "inventory");
			models.computeIfPresent(id, (key, base) -> new SpinningItemModel(base, models.get(GEAR)));
		});
	}

	private SpinningItemModel(BakedModel base, BakedModel gear) {
		super(base);
		this.gear = gear;
	}

	@Override
	public BakedModel applyTransform(ItemTransforms.TransformType context, PoseStack pose, boolean left) {
		originalModel.applyTransform(context, pose, left);
		return this;
	}

	@Override
	public List<BakedModel> getRenderPasses(ItemStack stack, boolean fabulous) {
		return List.of(this);
	}

	@Override
	public List<BakedQuad> getQuads(BlockState state, Direction side, RandomSource random) {
		var body = originalModel.getQuads(state, side, random);
		if (side != null) {
			return body;
		}
		var all = new ArrayList<>(body);
		double angle = 2 * Math.PI * (Util.getMillis() % 4000) / 4000;
		float cos = (float) Math.cos(angle);
		float sin = (float) Math.sin(angle);
		for (BakedQuad quad : gear.getQuads(state, null, random)) {
			int[] data = quad.getVertices().clone();
			for (int i = 0; i < data.length; i += data.length / 4) {
				float x = Float.intBitsToFloat(data[i]) - 7.5F / 16;
				float y = Float.intBitsToFloat(data[i + 1]) - 12F / 16;
				data[i] = Float.floatToRawIntBits(7.5F / 16 + cos * x - sin * y);
				data[i + 1] = Float.floatToRawIntBits(12F / 16 + sin * x + cos * y);
			}
			all.add(new BakedQuad(data, quad.getTintIndex(), quad.getDirection(), quad.getSprite(), quad.isShade(),
					quad.hasAmbientOcclusion()));
		}
		return all;
	}
}
