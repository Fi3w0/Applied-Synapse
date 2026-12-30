package com.fiw.synapse.clienttest.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.fiw.synapse.clienttest.RecordingGraphics;

import com.mojang.blaze3d.vertex.PoseStack;

import appeng.client.gui.style.Blitter;

/** AE2 sends its rectangles straight to the GPU. */
@Mixin(Blitter.class)
abstract class BlitterMixin {
	@Shadow private int a;

	@Inject(method = "blit(Lcom/mojang/blaze3d/vertex/PoseStack;I)V", remap = false, at = @At("HEAD"))
	private void record(PoseStack pose, int depth, CallbackInfo ci) {
		if (RecordingGraphics.current != null) {
			var source = (Blitter) (Object) this;
			var rect = source.getDestRect();
			int width = rect.getWidth() == 0 ? source.getSrcWidth() : rect.getWidth();
			int height = rect.getHeight() == 0 ? source.getSrcHeight() : rect.getHeight();
			RecordingGraphics.current.picture(pose.last().pose(), rect.getX(), rect.getY(), rect.getX() + width,
					rect.getY() + height, a / 255F);
		}
	}
}
