package com.fiw.synapse.ring;

import java.util.List;

import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import appeng.api.stacks.AEItemKey;

/**
 * Rocket supply card: while the player glides with an elytra, the offhand is topped up with
 * rockets from the network. Rockets already in the offhand are matched; an empty offhand gets
 * the plain rocket that flies longest. Rockets with firework stars are never picked.
 */
public final class RocketSupply {
	private RocketSupply() {
	}

	public static boolean needed(RingNetwork network, int kept) {
		var player = network.player();
		ItemStack offhand = player.getOffhandItem();
		return player.isFallFlying() && (offhand.isEmpty() || offhand.is(Items.FIREWORK_ROCKET) && offhand.getCount() < kept);
	}

	public static boolean topUp(RingNetwork network, RingSupply supply, int kept, double energyEach) {
		var player = network.player();
		ItemStack offhand = player.getOffhandItem();
		// The network may list a kind it cannot give: then the next one.
		for (AEItemKey key : offhand.isEmpty() ? supply.rocketKinds() : List.of(AEItemKey.of(offhand))) {
			if (RingSupply.isPlainRocket(key) && topUp(network, key, kept, energyEach)) {
				return true;
			}
		}
		return false;
	}

	private static boolean topUp(RingNetwork network, AEItemKey key, int kept, double energyEach) {
		var player = network.player();
		ItemStack offhand = player.getOffhandItem();
		int wanted = Math.min(kept, key.toStack().getMaxStackSize()) - offhand.getCount();
		long taken = wanted > 0 ? network.take(key, wanted, energyEach) : 0;
		if (taken <= 0) {
			return false;
		}
		if (offhand.isEmpty()) {
			player.setItemInHand(InteractionHand.OFF_HAND, key.toStack((int) taken));
		} else {
			offhand.grow((int) taken);
		}
		network.fired();
		return true;
	}
}
