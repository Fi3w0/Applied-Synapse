package com.fiw.synapse.mixin.client;

import com.mojang.blaze3d.vertex.PoseStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import com.fiw.synapse.client.hud.HudRoom;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;

import net.minecraft.client.gui.Gui;

/** The HUD learns where the scoreboard is. The item name and the message over the hotbar are moved by the loader. */
@Mixin(Gui.class)
public abstract class HudTextPlaceMixin {
	@WrapOperation(method = "displayScoreboardSidebar", require = 0, at = @At(value = "INVOKE",
			target = "Lnet/minecraft/client/gui/Gui;fill(Lcom/mojang/blaze3d/vertex/PoseStack;IIIII)V"))
	private void synapse$besideSidebar(PoseStack poses, int left, int top, int right, int bottom,
			int color, Operation<Void> draw) {
		HudRoom.sidebar(left, top, bottom);
		draw.call(poses, left, top, right, bottom, color);
	}
}
