package com.fiw.synapse.fabric.mixin.client;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

import com.fiw.synapse.fabric.client.model.GlowingFace;

import net.minecraft.client.renderer.block.model.BlockElementFace;

/** Keeps the light a model file gives a face. */
@Mixin(BlockElementFace.class)
abstract class FaceMixin implements GlowingFace {
	@Unique
	private int synapse$light;

	@Override
	public int synapse$light() {
		return synapse$light;
	}

	@Override
	public void synapse$setLight(int light) {
		synapse$light = light;
	}
}
