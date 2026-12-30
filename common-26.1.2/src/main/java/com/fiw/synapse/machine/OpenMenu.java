package com.fiw.synapse.machine;

import org.jetbrains.annotations.Nullable;

import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;

/** Finds the menu a packet is about. */
public final class OpenMenu {
	private OpenMenu() {
	}

	/**
	 * What every packet from a screen checks on the server before it changes anything: the menu with this id,
	 * if the sender really has it open and may still use it, else null.
	 */
	@Nullable
	public static <M extends AbstractContainerMenu> M of(Player sender, Class<M> type, int containerId) {
		M menu = shown(sender, type, containerId);
		return menu != null && menu.stillValid(sender) ? menu : null;
	}

	/** Client side: the menu with this id, unless the player closed it before the packet came. */
	@Nullable
	public static <M extends AbstractContainerMenu> M shown(Player player, Class<M> type, int containerId) {
		AbstractContainerMenu menu = player.containerMenu;
		return type.isInstance(menu) && menu.containerId == containerId ? type.cast(menu) : null;
	}
}
