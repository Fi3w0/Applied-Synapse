package com.fiw.synapse.clienttest.framemixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.fiw.synapse.clienttest.ClientLoader;

import net.minecraft.client.renderer.GameRenderer;

/** Tells the tests when a frame starts and ends. */
@Mixin(GameRenderer.class)
abstract class FrameMixin {
	@Inject(method = "render", at = @At("HEAD"))
	private void synapse$start(float partial, long nanos, boolean level, CallbackInfo call) {
		ClientLoader.frame(true);
	}

	@Inject(method = "render", at = @At("RETURN"))
	private void synapse$end(float partial, long nanos, boolean level, CallbackInfo call) {
		ClientLoader.frame(false);
	}
}
