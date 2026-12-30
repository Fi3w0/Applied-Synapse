package com.fiw.synapse.mixin.client;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

import com.fiw.synapse.client.hud.HudChat;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;

import net.minecraft.client.gui.components.ChatComponent;

/** The chat stands over the visor's health pane instead of covering it. Clicks on it move along. */
@Mixin(ChatComponent.class)
public abstract class ChatPlaceMixin {
	private static final String DRAW = "extractRenderState(Lnet/minecraft/client/gui/components/ChatComponent$ChatGraphicsAccess;"
			+ "IILnet/minecraft/client/gui/components/ChatComponent$DisplayMode;)V";

	@ModifyVariable(method = DRAW, at = @At("HEAD"), argsOnly = true, ordinal = 0, require = 0)
	private int synapse$overVisor(int screenHeight) {
		return screenHeight - HudChat.lift();
	}

	@ModifyReturnValue(method = "getHeight()I", at = @At("RETURN"), require = 0)
	private int synapse$onScreen(int height) {
		return HudChat.height(height);
	}
}
