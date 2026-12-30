package com.fiw.synapse.ring;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

import appeng.api.stacks.AEItemKey;

/** Quick deposit card: a key sends the main inventory, not the hotbar or armor, into the network. */
public final class QuickDeposit {
	/** Inventory slots 9 to 35: the main inventory above the hotbar. */
	private static final int FIRST = 9;
	private static final int LAST = 35;

	private QuickDeposit() {
	}

	/** The key was pressed: deposits, and answers with what happened or why nothing did. */
	public static Component press(Player player) {
		RingNetwork network = RingNetwork.connect(player);
		if (network == null) {
			return RingNetwork.whyNot(player);
		}
		if (!network.active(RingCard.QUICK_DEPOSIT)) {
			return unavailable(network.ring().stack(), RingCard.QUICK_DEPOSIT);
		}
		// The key works with no screen open. One that is still open here may show what is inside an item that
		// is about to leave (a Network Tool, a portable cell) and would go on giving it out.
		if (player.containerMenu != player.inventoryMenu && player instanceof ServerPlayer server) {
			server.closeContainer();
		}
		if (nothingToDeposit(player)) {
			return Component.translatable("ring.applied_synapse.deposit.empty");
		}
		long moved = deposit(network);
		if (moved == 0) {
			return Component.translatable("ring.applied_synapse.deposit.no_room");
		}
		return Component.translatable("ring.applied_synapse.deposit" + (nothingToDeposit(player) ? "ed" : ".partly"),
				moved);
	}

	/** Why the key of a card does nothing: the ring does not have it, or it is switched off. */
	static Component unavailable(ItemStack ring, RingCard card) {
		return Component.translatable("ring.applied_synapse.deposit."
				+ (MeRingItem.installed(ring, card) ? "off" : "no_card"),
				Component.translatable(RingContent.card(card).getDescriptionId()));
	}

	private static boolean nothingToDeposit(Player player) {
		for (int slot = FIRST; slot <= LAST; slot++) {
			if (!player.getInventory().getItem(slot).isEmpty()) {
				return false;
			}
		}
		return true;
	}

	/** Returns the number of items moved. */
	private static long deposit(RingNetwork network) {
		var inventory = network.player().getInventory();
		double energyEach = RingContent.settings.get().energyPerItem();
		long moved = 0;
		for (int slot = FIRST; slot <= LAST; slot++) {
			ItemStack stack = inventory.getItem(slot);
			if (stack.isEmpty()) {
				continue;
			}
			long given = network.give(AEItemKey.of(stack), stack.getCount(), energyEach);
			stack.shrink((int) given);
			moved += given;
		}
		if (moved > 0) {
			inventory.setChanged();
			network.fired();
		}
		return moved;
	}
}
