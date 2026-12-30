package com.fiw.synapse.machine;

import com.fiw.synapse.security.MenuGuard;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.ItemStack;

import appeng.api.upgrades.IUpgradeableObject;
import appeng.helpers.InventoryAction;
import appeng.menu.implementations.UpgradeableMenu;
import appeng.parts.AEBasePart;

/** {@link PartMenu} for the parts with upgrade slots, on AE2's own menu for those. */
public abstract class UpgradeablePartMenu<H extends IUpgradeableObject> extends UpgradeableMenu<H> {
	protected UpgradeablePartMenu(MenuType<?> type, int id, Inventory inventory, H host) {
		super(type, id, inventory, host);
	}

	@Override
	public boolean stillValid(Player player) {
		return super.stillValid(player)
				&& (!(getHost() instanceof AEBasePart part) || MenuGuard.isUsable(part, player, this));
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

	@Override
	public void swapSlotContents(int slotA, int slotB) {
		if (MenuGuard.canSwapSlots(this, getPlayer(), slotA, slotB)) {
			super.swapSlotContents(slotA, slotB);
		}
	}
}
