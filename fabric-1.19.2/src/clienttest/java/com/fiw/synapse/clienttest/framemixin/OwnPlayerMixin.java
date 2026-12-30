package com.fiw.synapse.clienttest.framemixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;

import net.minecraft.client.renderer.LevelRenderer;

/** Draws the player when the camera is somewhere else, as Forge does, for the photos of the ring. */
@Mixin(LevelRenderer.class)
abstract class OwnPlayerMixin {
	@ModifyExpressionValue(method = "renderLevel",
			at = @At(value = "CONSTANT", args = "classValue=net/minecraft/client/player/LocalPlayer"))
	private boolean synapse$drawn(boolean own) {
		return false;
	}
}
