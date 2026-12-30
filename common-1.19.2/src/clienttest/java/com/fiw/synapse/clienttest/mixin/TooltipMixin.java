package com.fiw.synapse.clienttest.mixin;

import com.fiw.synapse.clienttest.RecordingGraphics;
import com.mojang.math.Matrix4f;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTextTooltip;
import net.minecraft.client.renderer.MultiBufferSource;

/** Tells the lines of a tooltip from the texts of the screen below it. */
@Mixin(ClientTextTooltip.class)
abstract class TooltipMixin {
	@Inject(method = "renderText", at = @At("HEAD"))
	private void begin(Font font, int x, int y, Matrix4f pose, MultiBufferSource.BufferSource buffers, CallbackInfo ci) {
		mark(true);
	}

	@Inject(method = "renderText", at = @At("RETURN"))
	private void end(Font font, int x, int y, Matrix4f pose, MultiBufferSource.BufferSource buffers, CallbackInfo ci) {
		mark(false);
	}

	private static void mark(boolean on) {
		if (RecordingGraphics.current != null) {
			RecordingGraphics.current.tooltip(on);
		}
	}
}
