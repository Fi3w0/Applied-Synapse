package com.fiw.synapse.ring;

import java.util.List;

import org.jetbrains.annotations.Nullable;

import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.BlockHitResult;

import appeng.api.implementations.blockentities.IWirelessAccessPoint;
import appeng.core.definitions.AEItems;
import appeng.helpers.WirelessTerminalMenuHost;
import appeng.items.tools.powered.WirelessTerminalItem;
import appeng.menu.locator.ItemMenuHostLocator;

/**
 * How far a wireless terminal in the player's hands would reach. AE2 works that out in its terminals
 * alone, and that is where add-ons with range or dimension cards for access points change it.
 */
final class TerminalReach extends WirelessTerminalMenuHost<WirelessTerminalItem> {
	private TerminalReach(Player player) {
		super(AEItems.WIRELESS_TERMINAL.asItem(), player, new Unheld(AEItems.WIRELESS_TERMINAL.stack()),
				(user, menu) -> {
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
			if (reach.getAccessPointSignal(accessPoint).distanceSquared() < Double.MAX_VALUE) {
				return true;
			}
		}
		return false;
	}

	/** A terminal that is in no inventory. */
	private record Unheld(ItemStack stack) implements ItemMenuHostLocator {
		@Override
		public ItemStack locateItem(Player player) {
			return stack;
		}

		@Override
		@Nullable
		public BlockHitResult hitResult() {
			return null;
		}
	}
}
