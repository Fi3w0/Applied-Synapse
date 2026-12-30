package com.fiw.synapse.neoforge.clienttest.mixin;

import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.fiw.synapse.neoforge.clienttest.RecordingGraphics;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTextTooltip;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.util.FormattedCharSequence;

/** Capture tooltip lines after NeoForge has wrapped and placed them. */
@Mixin(ClientTextTooltip.class)
abstract class TooltipMixin {
	@Shadow @Final private FormattedCharSequence text;

	@Inject(method = "renderText", at = @At("HEAD"), cancellable = true)
	private void record(Font font, int x, int y, Matrix4f pose, MultiBufferSource.BufferSource buffers, CallbackInfo ci) {
		if (buffers instanceof RecordingGraphics.Buffers recording) {
			recording.tooltip(font, text, x, y, pose);
			ci.cancel();
		}
	}
}
