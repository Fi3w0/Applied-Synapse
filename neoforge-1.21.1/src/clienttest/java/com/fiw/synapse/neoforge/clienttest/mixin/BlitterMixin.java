package com.fiw.synapse.neoforge.clienttest.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.fiw.synapse.neoforge.clienttest.RecordingGraphics;

import net.minecraft.client.gui.GuiGraphics;

import appeng.client.gui.style.Blitter;

/** AE2 sends its rectangles straight to the GPU. */
@Mixin(Blitter.class)
abstract class BlitterMixin {
	@Shadow private int a;

	@Inject(method = "blit", at = @At("HEAD"), cancellable = true)
	private void record(GuiGraphics graphics, CallbackInfo ci) {
		if (graphics instanceof RecordingGraphics recording) {
			var source = (Blitter) (Object) this;
			var rect = source.getDestRect();
			recording.picture(rect.getX(), rect.getY(), rect.getWidth() == 0 ? source.getSrcWidth() : rect.getWidth(),
					rect.getHeight() == 0 ? source.getSrcHeight() : rect.getHeight(), a);
			ci.cancel();
		}
	}
}
