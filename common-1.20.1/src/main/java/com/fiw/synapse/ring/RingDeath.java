package com.fiw.synapse.ring;

import java.util.Map;
import java.util.WeakHashMap;

import com.fiw.synapse.ring.terminal.RingTerminal;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameRules;

/**
 * The ring slot at a player's death. Grave mods know the inventory, not our slot, so the ring goes there first and ends up
 * in the grave with everything else. With no room left it falls like the inventory does.
 */
public final class RingDeath {
	/** Rings put into the inventory by a death that may still be called off. */
	private static final Map<Player, ItemStack> STOWED = new WeakHashMap<>();

	/** Call as a death begins, before any other mod looks at the inventory. */
	public static void begins(Player player) {
		RingTerminal.settle(player);
		STOWED.remove(player);
		ItemStack ring = RingContent.slot.get(player);
		int free = ring.isEmpty() || !loses(player) ? Inventory.NOT_FOUND_INDEX : freeSlot(player.getInventory());
		if (free != Inventory.NOT_FOUND_INDEX) {
			RingContent.slot.set(player, ItemStack.EMPTY);
			player.getInventory().setItem(free, ring);
			STOWED.put(player, ring);
		}
	}

	/** Another mod kept the player alive: the ring goes back on, if it is still where it was put. */
	public static void calledOff(Player player) {
		ItemStack ring = STOWED.remove(player);
		Inventory inventory = player.getInventory();
		for (int slot = 0; ring != null && slot < inventory.getContainerSize(); slot++) {
			if (inventory.getItem(slot) == ring && !ring.isEmpty() && RingContent.slot.get(player).isEmpty()) {
				inventory.setItem(slot, ItemStack.EMPTY);
				RingContent.slot.set(player, ring);
				return;
			}
		}
	}

	/** Takes a ring that found no room out of its slot, to drop it. Empty when there is none or the player keeps it. */
	public static ItemStack takeForDrop(Player player) {
		STOWED.remove(player);
		if (!loses(player)) {
			return ItemStack.EMPTY;
		}
		RingTerminal.settle(player);
		ItemStack ring = RingContent.slot.get(player);
		if (!ring.isEmpty()) {
			RingContent.slot.set(player, ItemStack.EMPTY);
		}
		return ring;
	}

	private static boolean loses(Player player) {
		return player.level() instanceof ServerLevel level && !player.isSpectator()
				&& !level.getGameRules().getBoolean(GameRules.RULE_KEEPINVENTORY);
	}

	/** From the back, so the hotbar keeps its order; the offhand last. */
	private static int freeSlot(Inventory inventory) {
		for (int slot = Inventory.INVENTORY_SIZE - 1; slot >= 0; slot--) {
			if (inventory.getItem(slot).isEmpty()) {
				return slot;
			}
		}
		return inventory.getItem(Inventory.SLOT_OFFHAND).isEmpty() ? Inventory.SLOT_OFFHAND : Inventory.NOT_FOUND_INDEX;
	}

	private RingDeath() {
	}
}
