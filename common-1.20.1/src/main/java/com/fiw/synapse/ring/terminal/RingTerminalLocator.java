package com.fiw.synapse.ring.terminal;

import com.fiw.synapse.admin.FeatureToggleManager;
import com.fiw.synapse.core.admin.FeatureId;

import java.util.function.BiConsumer;
import java.util.function.BiFunction;

import org.jetbrains.annotations.Nullable;

import appeng.api.implementations.menuobjects.ItemMenuHost;
import appeng.helpers.WirelessCraftingTerminalMenuHost;
import appeng.helpers.WirelessTerminalMenuHost;
import appeng.items.tools.powered.WirelessCraftingTerminalItem;
import appeng.items.tools.powered.WirelessTerminalItem;
import appeng.menu.ISubMenu;
import appeng.menu.locator.MenuLocator;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/** Tells AE2's terminal screens that their terminal is the one in the worn ring. */
public record RingTerminalLocator() implements MenuLocator {
	public static final RingTerminalLocator INSTANCE = new RingTerminalLocator();
	/** Makes the screen's host for a terminal an add-on has its own screens for, or null. */
	public static BiFunction<Player, ItemStack, ItemMenuHost> addonHost = (player, terminal) -> null;

	public ItemStack locateItem(Player player) {
		return player.level().isClientSide() || FeatureToggleManager.isEnabled(FeatureId.ME_RING)
				? RingTerminal.live(player) : ItemStack.EMPTY;
	}

	@Override
	@Nullable
	public <T> T locate(Player player, Class<T> hostInterface) {
		ItemMenuHost host = host(player, locateItem(player));
		if (host instanceof RingTerminalHost inRing) {
			inRing.synapse$inRing();
		}
		return hostInterface.isInstance(host) ? hostInterface.cast(host) : null;
	}

	@Nullable
	private static ItemMenuHost host(Player player, ItemStack terminal) {
		if (terminal.isEmpty()) {
			return null;
		}
		ItemMenuHost addon = addonHost.apply(player, terminal);
		if (addon != null) {
			return addon;
		}
		BiConsumer<Player, ISubMenu> back = (user, menu) -> RingTerminalKeys.open(user, true);
		Class<?> kind = terminal.getItem().getClass();
		if (kind == WirelessCraftingTerminalItem.class) {
			return new WirelessCraftingTerminalMenuHost(player, null, terminal, back);
		}
		return kind == WirelessTerminalItem.class ? new WirelessTerminalMenuHost(player, null, terminal, back) : null;
	}

	@Override
	public String toString() {
		return "ring";
	}
}
