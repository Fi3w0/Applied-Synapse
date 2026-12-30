package com.fiw.synapse.mixin;

import com.fiw.synapse.integration.WirelessLibTerminals;
import com.fiw.synapse.ring.terminal.RingTerminalLocator;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import appeng.menu.locator.MenuLocator;
import net.minecraft.world.entity.player.Player;

/** Where AE2WTLib looks for a terminal, for its keys, magnet and restock: the ring comes first. */
@Pseudo
@Mixin(targets = "de.mari_023.ae2wtlib.wut.WUTHandler", remap = false)
abstract class WirelessLibFinderMixin {
	@Inject(method = "findTerminal", at = @At("HEAD"), cancellable = true, require = 0, remap = false)
	private static void synapse$inRing(Player player, String kind, CallbackInfoReturnable<MenuLocator> info) {
		if (WirelessLibTerminals.is(RingTerminalLocator.INSTANCE.locateItem(player), kind)) {
			info.setReturnValue(RingTerminalLocator.INSTANCE);
		}
	}
}
