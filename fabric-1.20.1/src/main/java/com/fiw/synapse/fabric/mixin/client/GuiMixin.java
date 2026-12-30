package com.fiw.synapse.fabric.mixin.client;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.fiw.synapse.client.hud.CyberHud;
import com.fiw.synapse.client.hud.HudRoom;
import com.fiw.synapse.client.hud.RingHud;
import com.fiw.synapse.fabric.client.HudRegistration;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;

import com.mojang.blaze3d.vertex.PoseStack;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

/** The HUD's place among the game's own parts, the parts it stands in for, and the texts that make room for it. */
@Mixin(Gui.class)
abstract class GuiMixin {
	/** What the item name leaves free below itself in vanilla. */
	private static final int NAME_FROM_BOTTOM = 59;

	@Shadow
	protected ItemStack lastToolHighlight;
	@Shadow
	protected Component overlayMessageString;

	@Shadow
	public abstract Font getFont();

	/** Under the item name, effects and texts. */
	@Inject(method = "render", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/client/gui/Gui;renderVehicleHealth(Lnet/minecraft/client/gui/GuiGraphics;)V",
			shift = At.Shift.AFTER))
	private void synapse$visor(GuiGraphics graphics, float partial, CallbackInfo call) {
		CyberHud.render(graphics, partial);
	}

	/** Under the chat, over everything else. */
	@Inject(method = "render", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/client/gui/components/ChatComponent;render(Lnet/minecraft/client/gui/GuiGraphics;III)V"))
	private void synapse$popups(GuiGraphics graphics, float partial, CallbackInfo call) {
		RingHud.render(graphics, partial);
	}

	@Inject(method = { "renderCrosshair", "renderPlayerHealth", "renderVehicleHealth" }, at = @At("HEAD"), cancellable = true)
	private void synapse$bars(GuiGraphics graphics, CallbackInfo call) {
		synapse$replace(call);
	}

	@Inject(method = "renderHotbar", at = @At("HEAD"), cancellable = true)
	private void synapse$hotbar(float partial, GuiGraphics graphics, CallbackInfo call) {
		synapse$replace(call);
	}

	@Inject(method = "renderExperienceBar", at = @At("HEAD"), cancellable = true)
	private void synapse$experience(GuiGraphics graphics, int left, CallbackInfo call) {
		synapse$replace(call);
	}

	@Inject(method = "renderJumpMeter", at = @At("HEAD"), cancellable = true)
	private void synapse$jump(CallbackInfo call) {
		synapse$replace(call);
	}

	private static void synapse$replace(CallbackInfo call) {
		if (HudRegistration.replacesVanilla()) {
			call.cancel();
		}
	}

	@ModifyExpressionValue(method = "renderSelectedItemName", at = @At(value = "FIELD",
			target = "Lnet/minecraft/client/gui/Gui;screenHeight:I"))
	private int synapse$itemNameOverVisor(int height) {
		int fromBottom = HudRoom.itemName(getFont().width(lastToolHighlight.getHoverName()));
		return height - Math.max(0, fromBottom - NAME_FROM_BOTTOM);
	}

	@WrapOperation(method = "render", at = @At(value = "INVOKE", ordinal = 0,
			target = "Lcom/mojang/blaze3d/vertex/PoseStack;translate(FFF)V"))
	private void synapse$messageOverVisor(PoseStack pose, float x, float y, float z,
			Operation<Void> translate) {
		int fromBottom = HudRoom.message(getFont().width(overlayMessageString));
		int height = Minecraft.getInstance().getWindow().getGuiScaledHeight();
		translate.call(pose, x, fromBottom == 0 ? y : Math.min(y, height - fromBottom), z);
	}
}
