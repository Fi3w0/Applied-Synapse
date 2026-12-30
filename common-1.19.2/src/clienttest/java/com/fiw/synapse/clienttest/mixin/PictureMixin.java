package com.fiw.synapse.clienttest.mixin;

import com.fiw.synapse.clienttest.RecordingGraphics;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.math.Matrix4f;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import net.minecraft.client.gui.GuiComponent;

/** Every flat picture ends up in one method, and every clip area is set by the other two. */
@Mixin(GuiComponent.class)
abstract class PictureMixin {
	@Inject(method = "innerBlit(Lcom/mojang/math/Matrix4f;IIIIIFFFF)V", at = @At("HEAD"))
	private static void picture(Matrix4f pose, int left, int right, int top, int bottom, int depth, float u0, float u1,
			float v0, float v1, CallbackInfo ci) {
		if (RecordingGraphics.current != null) {
			RecordingGraphics.current.picture(pose, left, top, right, bottom, RenderSystem.getShaderColor()[3]);
		}
	}

	@Inject(method = "enableScissor", at = @At("HEAD"))
	private static void clip(int left, int top, int right, int bottom, CallbackInfo ci) {
		if (RecordingGraphics.current != null) {
			RecordingGraphics.current.clip(left, top, right, bottom);
		}
	}

	@Inject(method = "disableScissor", at = @At("HEAD"))
	private static void noClip(CallbackInfo ci) {
		if (RecordingGraphics.current != null) {
			RecordingGraphics.current.noClip();
		}
	}
}
