package com.fiw.synapse.neoforge.mixin;

import com.fiw.synapse.neoforge.integration.WirelessLibTerminals;
import com.fiw.synapse.ring.terminal.RingTerminalLocator;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import appeng.menu.locator.ItemMenuHostLocator;
import net.minecraft.world.entity.player.Player;

/** Where AE2WTLib looks for a terminal, for its keys, magnet and restock: the ring comes first. */
@Pseudo
@Mixin(targets = "de.mari_023.ae2wtlib.api.terminal.WUTHandler", remap = false)
abstract class WirelessLibFinderMixin {
	@Inject(method = "findTerminal", at = @At("HEAD"), cancellable = true, require = 0)
	private static void applied_synapse$inRing(Player player, @Coerce Object kind,
			CallbackInfoReturnable<ItemMenuHostLocator> info) {
		if (WirelessLibTerminals.is(RingTerminalLocator.INSTANCE.locateItem(player), kind)) {
			info.setReturnValue(RingTerminalLocator.INSTANCE);
		}
	}
}
