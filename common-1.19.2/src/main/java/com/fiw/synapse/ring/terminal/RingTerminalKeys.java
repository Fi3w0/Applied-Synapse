package com.fiw.synapse.ring.terminal;

import java.util.OptionalLong;

import appeng.api.features.HotkeyAction;
import appeng.api.features.Locatables;
import appeng.core.localization.PlayerMessages;
import appeng.items.tools.powered.WirelessCraftingTerminalItem;
import appeng.items.tools.powered.WirelessTerminalItem;
import appeng.menu.MenuOpener;
import appeng.menu.locator.MenuLocators;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/** AE2's own key for wireless terminals opens the one in the ring, before any in the inventory. */
public final class RingTerminalKeys {
	private RingTerminalKeys() {
	}

	/** Once, after AE2 has set up its keys. */
	public static void register() {
		MenuLocators.register(RingTerminalLocator.class, (locator, buffer) -> {
		}, buffer -> RingTerminalLocator.INSTANCE);
		HotkeyAction.register(player -> open(player, false), HotkeyAction.WIRELESS_TERMINAL);
	}

	/** @param returning back from a screen that was opened from the terminal */
	static boolean open(Player player, boolean returning) {
		ItemStack terminal = RingTerminalLocator.INSTANCE.locateItem(player);
		Class<?> kind = terminal.getItem().getClass();
		if (kind != WirelessTerminalItem.class && kind != WirelessCraftingTerminalItem.class) {
			return false;
		}
		// Add-ons open their own: AE2WTLib gives AE2's crafting terminal another screen.
		if (RingTerminalLocator.addonHost.apply(player, terminal) != null) {
			return false;
		}
		WirelessTerminalItem item = (WirelessTerminalItem) terminal.getItem();
		OptionalLong key = item.getGridKey(terminal);
		if (key.isEmpty()) {
			player.sendSystemMessage(PlayerMessages.DeviceNotLinked.text());
			return false;
		}
		if (Locatables.securityStations().get(player.level, key.getAsLong()) == null) {
			player.sendSystemMessage(PlayerMessages.StationCanNotBeLocated.text());
			return false;
		}
		if (!item.hasPower(player, 0.5, terminal)) {
			player.sendSystemMessage(PlayerMessages.DeviceNotPowered.text());
			return false;
		}
		return MenuOpener.open(item.getMenuType(), player, RingTerminalLocator.INSTANCE, returning);
	}
}
