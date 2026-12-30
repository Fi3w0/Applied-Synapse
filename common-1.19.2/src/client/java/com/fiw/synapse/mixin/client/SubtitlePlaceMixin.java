package com.fiw.synapse.mixin.client;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

import com.fiw.synapse.client.hud.HudRoom;

import net.minecraft.client.gui.components.SubtitleOverlay;

/** The subtitles stand over the visor's food pane instead of covering it. */
@Mixin(SubtitleOverlay.class)
public abstract class SubtitlePlaceMixin {
	@ModifyArg(method = "render", index = 1, require = 0, at = @At(value = "INVOKE",
			target = "Lcom/mojang/blaze3d/vertex/PoseStack;translate(DDD)V"))
	private double synapse$overVisor(double y) {
		return y - HudRoom.subtitleLift();
	}
}
