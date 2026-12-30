package com.fiw.synapse.fabric.client.model;

import net.fabricmc.fabric.api.renderer.v1.model.ForwardingBakedModel;

import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;

/**
 * A block model with glowing faces, handed to the world through Fabric's own rendering interface. There the light
 * kept in a face counts; Sodium takes no notice of it in a plain model.
 */
final class GlowingModel extends ForwardingBakedModel {
	private GlowingModel(BakedModel model) {
		wrapped = model;
	}

	/** The model itself when nothing on it glows. */
	static BakedModel of(BakedModel model) {
		return glows(model) ? new GlowingModel(model) : model;
	}

	private static boolean glows(BakedModel model) {
		RandomSource random = RandomSource.create(0);
		if (model.getQuads(null, null, random).stream().anyMatch(GlowingModel::glows)) {
			return true;
		}
		for (Direction side : Direction.values()) {
			if (model.getQuads(null, side, random).stream().anyMatch(GlowingModel::glows)) {
				return true;
			}
		}
		return false;
	}

	private static boolean glows(BakedQuad quad) {
		return quad instanceof GlowingQuad;
	}

	@Override
	public boolean isVanillaAdapter() {
		return false;
	}
}
