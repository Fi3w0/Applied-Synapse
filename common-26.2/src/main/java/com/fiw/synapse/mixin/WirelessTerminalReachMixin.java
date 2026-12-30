package com.fiw.synapse.mixin;

import com.fiw.synapse.ring.Rings;
import com.fiw.synapse.ring.terminal.RingTerminal;
import com.fiw.synapse.ring.terminal.RingTerminalLocator;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import appeng.api.implementations.blockentities.IWirelessAccessPoint;
import appeng.api.implementations.menuobjects.ItemMenuHost;
import appeng.helpers.WirelessTerminalMenuHost;
import appeng.items.tools.powered.WirelessTerminalItem;
import appeng.menu.locator.ItemMenuHostLocator;
import net.minecraft.world.entity.player.Player;

/** The terminal in a ring reaches as far as the ring: with a Signal Card, any access point of the network. */
@Mixin(WirelessTerminalMenuHost.class)
abstract class WirelessTerminalReachMixin extends ItemMenuHost<WirelessTerminalItem> {
	/** Blocks from the access point that the terminal pays for. As at that distance, the Recharge Card keeps up. */
	private static final double SIGNAL_DISTANCE = 32;

	private WirelessTerminalReachMixin(WirelessTerminalItem item, Player player, ItemMenuHostLocator locator) {
		super(item, player, locator);
	}

	@Inject(method = "getAccessPointSignal", at = @At("RETURN"), cancellable = true)
	private void applied_synapse$signalCard(IWirelessAccessPoint accessPoint,
			CallbackInfoReturnable<WirelessTerminalMenuHost.AccessPointSignal> info) {
		if (getLocator() instanceof RingTerminalLocator && info.getReturnValue().distanceSquared() == Double.MAX_VALUE
				&& accessPoint.isActive() && RingTerminal.signal(Rings.peek(getPlayer()))) {
			double square = SIGNAL_DISTANCE * SIGNAL_DISTANCE;
			info.setReturnValue(new WirelessTerminalMenuHost.AccessPointSignal(square, square));
		}
	}
}
