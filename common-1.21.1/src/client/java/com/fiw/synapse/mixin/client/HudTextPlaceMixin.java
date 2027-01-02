package com.fiw.synapse.mixin.client;

import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

import com.fiw.synapse.client.hud.HudRoom;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

/**
 * The item name and the message over the hotbar go above the visor's panes when they are too wide to
 * fit between them, and the HUD learns where the scoreboard is.
 */
@Mixin(Gui.class)
public abstract class HudTextPlaceMixin {
	@Shadow
	@Nullable
	private Component overlayMessageString;
	@Shadow
	private ItemStack lastToolHighlight;

	@Shadow
	public abstract Font getFont();

	@ModifyVariable(method = "renderSelectedItemName(Lnet/minecraft/client/gui/GuiGraphics;I)V",
			at = @At("HEAD"), argsOnly = true, ordinal = 0, require = 0)
	private int synapse$itemNameOverVisor(int fromBottom) {
		return Math.max(fromBottom, HudRoom.itemName(getFont().width(lastToolHighlight.getHoverName())));
	}

	@ModifyArg(method = "renderOverlayMessage", index = 1, require = 0, at = @At(value = "INVOKE",
			target = "Lcom/mojang/blaze3d/vertex/PoseStack;translate(FFF)V"))
	private float synapse$messageOverVisor(float y) {
		int fromBottom = HudRoom.message(getFont().width(overlayMessageString));
		int height = Minecraft.getInstance().getWindow().getGuiScaledHeight();
		return fromBottom == 0 ? y : Math.min(y, height - fromBottom);
	}

	@WrapOperation(method = "lambda$displayScoreboardSidebar$14", require = 0, at = @At(value = "INVOKE",
			target = "Lnet/minecraft/client/gui/GuiGraphics;fill(IIIII)V"))
	private void synapse$besideSidebar(GuiGraphics graphics, int left, int top, int right, int bottom,
			int color, Operation<Void> draw) {
		HudRoom.sidebar(left, top, bottom);
		draw.call(graphics, left, top, right, bottom, color);
	}
}
