package com.fiw.synapse.client.compat;

import java.util.function.Function;

import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.resources.ResourceLocation;

/** Models that belong to no block state or item. The game finds only those two kinds; each loader adds its own way. */
public final class ExtraModels {
	/** Set by the loader's client start. */
	public static Function<ResourceLocation, BakedModel> find;

	private ExtraModels() {
	}
}
