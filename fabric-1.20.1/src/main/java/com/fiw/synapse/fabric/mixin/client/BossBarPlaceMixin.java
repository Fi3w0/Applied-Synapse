package com.fiw.synapse.fabric.mixin.client;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.fiw.synapse.client.hud.RingHud;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.BossHealthOverlay;
import net.minecraft.world.BossEvent;

/** Tells the HUD how far down the boss bars reach. */
@Mixin(BossHealthOverlay.class)
abstract class BossBarPlaceMixin {
	@Inject(method = "drawBar(Lnet/minecraft/client/gui/GuiGraphics;IILnet/minecraft/world/BossEvent;)V", at = @At("HEAD"))
	private void synapse$below(GuiGraphics graphics, int x, int y, BossEvent event, CallbackInfo call) {
		RingHud.belowBossBar(y + 7);
	}
}
