package com.fiw.synapse.mixin.client;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;

import com.fiw.synapse.client.hud.HudChat;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;

import net.minecraft.client.gui.components.ChatComponent;

/** The chat stands over the visor's health pane instead of covering it. Clicks on it move along. */
@Mixin(ChatComponent.class)
public abstract class ChatPlaceMixin {
	@ModifyExpressionValue(method = "render", require = 0, at = @At(value = "INVOKE",
			target = "Lnet/minecraft/client/gui/GuiGraphics;guiHeight()I"))
	private int synapse$drawHeight(int height) {
		return height - HudChat.lift();
	}

	@ModifyExpressionValue(method = { "screenToChatY", "handleChatQueueClicked" }, require = 0, at = @At(value = "INVOKE",
			target = "Lcom/mojang/blaze3d/platform/Window;getGuiScaledHeight()I"))
	private int synapse$overVisor(int screenHeight) {
		return screenHeight - HudChat.lift();
	}

	@ModifyReturnValue(method = "getHeight()I", at = @At("RETURN"), require = 0)
	private int synapse$onScreen(int height) {
		return HudChat.height(height);
	}
}
