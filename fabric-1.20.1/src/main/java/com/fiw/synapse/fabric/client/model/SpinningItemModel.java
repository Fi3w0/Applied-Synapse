package com.fiw.synapse.fabric.client.model;

import java.util.ArrayList;
import java.util.List;

import com.fiw.synapse.AppliedSynapse;

import net.fabricmc.fabric.api.renderer.v1.model.ForwardingBakedModel;

import net.minecraft.Util;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;

/** Turns the separate wrench gear about its axle once every four seconds. */
final class SpinningItemModel extends ForwardingBakedModel {
	static final ResourceLocation GEAR = AppliedSynapse.id("item/synapse_wrench_gear");

	private final BakedModel gear;

	SpinningItemModel(BakedModel base, BakedModel gear) {
		this.wrapped = base;
		this.gear = gear;
	}

	@Override
	public List<BakedQuad> getQuads(BlockState state, Direction side, RandomSource random) {
		var body = wrapped.getQuads(state, side, random);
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
			all.add(GlowingQuad.moved(quad, data));
		}
		return all;
	}
}
