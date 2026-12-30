package com.fiw.synapse.machine;

import com.fiw.synapse.security.MenuGuard;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.ItemStack;

import appeng.helpers.InventoryAction;
import appeng.menu.AEBaseMenu;

/**
 * AE2's packets for filter slots, slot actions and swaps change a menu without asking whether its player may
 * still use it. Here they ask {@link #stillValid} first. Menus on another menu of AE2 repeat these three.
 */
public abstract class CheckedMenu extends AEBaseMenu {
	protected CheckedMenu(MenuType<?> type, int id, Inventory inventory, Object host) {
		super(type, id, inventory, host);
	}

	@Override
	public void setFilter(int slotIndex, ItemStack stack) {
		if (isClientSide() || stillValid(getPlayer())) {
			super.setFilter(slotIndex, stack);
		}
	}

	@Override
	public void doAction(ServerPlayer player, InventoryAction action, int slot, long id) {
		if (stillValid(player)) {
			super.doAction(player, action, slot, id);
		}
	}

	/** AE2 moves a whole group of slots with this and does not ask, as Minecraft does, whether they give anything. */
	@Override
	public ItemStack quickMoveStack(Player player, int slot) {
		return getSlot(slot).mayPickup(player) ? super.quickMoveStack(player, slot) : ItemStack.EMPTY;
	}

	@Override
	public void swapSlotContents(int slotA, int slotB) {
		if (MenuGuard.canSwapSlots(this, getPlayer(), slotA, slotB)) {
			super.swapSlotContents(slotA, slotB);
		}
	}
}
