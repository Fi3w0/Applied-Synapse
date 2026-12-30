package com.fiw.synapse.ring;

import net.minecraft.util.Prediction;
import net.minecraft.world.item.ItemStack;

import appeng.api.stacks.AEItemKey;

/**
 * Where a card puts what it cannot use: the network, then the inventory, then the ground. Not in the
 * inventory of a player the food just killed: that has already dropped and is gone after respawning.
 */
final class Leftovers {
	private Leftovers() {
	}

	static void store(RingNetwork network, ItemStack stack) {
		if (stack.isEmpty()) {
			return;
		}
		AEItemKey key = AEItemKey.of(stack);
		long given = network.give(key, stack.getCount(), 0);
		stack.shrink((int) given);
		if (!stack.isEmpty()
				&& (!network.player().isAlive() || !network.player().getInventory().add(stack))) {
			network.player().drop(stack, false, Prediction.SERVER_ONLY);
		}
	}
}
