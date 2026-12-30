package com.fiw.synapse.ring.terminal;

import appeng.api.features.HotkeyAction;
import appeng.items.tools.powered.WirelessCraftingTerminalItem;
import appeng.items.tools.powered.WirelessTerminalItem;
import appeng.menu.locator.MenuLocators;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;

/** AE2's own key for wireless terminals opens the one in the ring, before any in the inventory. */
public final class RingTerminalKeys {
	private RingTerminalKeys() {
	}

	/** Once, after AE2 has set up its keys. */
	public static void register() {
		MenuLocators.register(RingTerminalLocator.class, (locator, buffer) -> {
		}, buffer -> RingTerminalLocator.INSTANCE);
		HotkeyAction.register(RingTerminalKeys::open, HotkeyAction.WIRELESS_TERMINAL);
	}

	private static boolean open(Player player) {
		Item terminal = RingTerminalLocator.INSTANCE.locateItem(player).getItem();
		// Add-ons open their own terminals: AE2WTLib's stand in for AE2's and have other screens.
		if (terminal.getClass() != WirelessTerminalItem.class && terminal.getClass() != WirelessCraftingTerminalItem.class) {
			return false;
		}
		return ((WirelessTerminalItem) terminal).openFromInventory(player, RingTerminalLocator.INSTANCE);
	}
}
