package com.fiw.synapse.clienttest.mixin;

import com.fiw.synapse.clienttest.RecordingGraphics;
import com.mojang.math.Matrix4f;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

/** Every text ends up in one of these two. */
@Mixin(Font.class)
abstract class FontMixin {
	@Inject(method = "drawInternal(Ljava/lang/String;FFIZLcom/mojang/math/Matrix4f;Lnet/minecraft/client/renderer/MultiBufferSource;ZIIZ)I",
			at = @At("HEAD"))
	private void string(String text, float x, float y, int color, boolean shadow, Matrix4f pose, MultiBufferSource buffers,
			boolean seeThrough, int background, int light, boolean bidirectional, CallbackInfoReturnable<Integer> cir) {
		if (RecordingGraphics.current != null) {
			RecordingGraphics.current.text((Font) (Object) this, Component.literal(text).getVisualOrderText(), x, y, color,
					pose);
		}
	}

	@Inject(method = "drawInternal(Lnet/minecraft/util/FormattedCharSequence;FFIZLcom/mojang/math/Matrix4f;Lnet/minecraft/client/renderer/MultiBufferSource;ZII)I",
			at = @At("HEAD"))
	private void sequence(FormattedCharSequence text, float x, float y, int color, boolean shadow, Matrix4f pose,
			MultiBufferSource buffers, boolean seeThrough, int background, int light, CallbackInfoReturnable<Integer> cir) {
		if (RecordingGraphics.current != null) {
			RecordingGraphics.current.text((Font) (Object) this, text, x, y, color, pose);
		}
	}
}
