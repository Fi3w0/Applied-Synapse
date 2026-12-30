package com.fiw.synapse.fabric.mixin.client;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.fiw.synapse.client.compat.GuiGraphics;
import com.fiw.synapse.client.ring.RingSlotFrame;

import com.mojang.blaze3d.vertex.PoseStack;

import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;

/** Draws the frame of the ring slot on the inventory's background, under the items. */
@Mixin(AbstractContainerScreen.class)
abstract class RingSlotFrameMixin {
	@Inject(method = "render", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/client/gui/screens/inventory/AbstractContainerScreen;renderBg(Lcom/mojang/blaze3d/vertex/PoseStack;FII)V",
			shift = At.Shift.AFTER))
	private void synapse$frame(PoseStack pose, int mouseX, int mouseY, float partial, CallbackInfo call) {
		RingSlotFrame.draw((AbstractContainerScreen<?>) (Object) this, new GuiGraphics(pose), mouseX, mouseY);
	}
}
