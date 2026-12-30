package com.fiw.synapse.ring;

import java.util.List;


import net.minecraft.world.entity.player.Player;

import appeng.api.implementations.blockentities.IWirelessAccessPoint;
import appeng.core.definitions.AEItems;
import appeng.helpers.WirelessTerminalMenuHost;

/**
 * How far a wireless terminal in the player's hands would reach. AE2 works that out in its terminals
 * alone, and that is where add-ons with range or dimension cards for access points change it.
 */
final class TerminalReach extends WirelessTerminalMenuHost {
	private TerminalReach(Player player) {
		super(player, null, AEItems.WIRELESS_TERMINAL.stack(), (user, menu) -> {
		});
	}

	/** Whether a terminal reaches one of these access points. */
	static boolean any(Player player, List<IWirelessAccessPoint> accessPoints) {
		TerminalReach reach = null;
		for (IWirelessAccessPoint accessPoint : accessPoints) {
			if (!accessPoint.isActive()) {
				continue;
			}
			if (reach == null) {
				reach = new TerminalReach(player);
			}
			if (reach.getWapSqDistance(accessPoint) < Double.MAX_VALUE) {
				return true;
			}
		}
		return false;
	}
}
