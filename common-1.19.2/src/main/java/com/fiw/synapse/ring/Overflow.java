package com.fiw.synapse.ring;

import com.fiw.synapse.mixin.ItemEntityAccessor;

import net.minecraft.stats.Stats;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

import appeng.api.stacks.AEItemKey;

/** Overflow card: items the player walks over go into the network once the inventory has no room for them. */
public final class Overflow {
	/** A player standing in a pile touches each item every tick; the network is asked less often. */
	private static final int TRY_TICKS = 5;

	private Overflow() {
	}

	/** Whether this player could take the item now, had they the room. */
	public static boolean mayPickUp(Player player, ItemEntity entity) {
		var target = ((ItemEntityAccessor) entity).synapse$target();
		return !entity.hasPickUpDelay() && (target == null || target.equals(player.getUUID()));
	}

	/** The player touches an item they may take. Returns whether all of it went into the network. */
	public static boolean pickUp(Player player, ItemEntity entity) {
		ItemStack stack = entity.getItem();
		if (entity.tickCount % TRY_TICKS != 0 || stack.isEmpty() || player.getAbilities().instabuild || hasRoom(player, stack)) {
			return false;
		}
		WornStack worn = Rings.worn(player);
		if (worn == null || !MeRingItem.active(worn.stack(), RingCard.OVERFLOW)) {
			return false;
		}
		RingNetwork network = RingNetwork.connect(player);
		if (network == null) {
			return false;
		}
		int given = (int) network.give(AEItemKey.of(stack), stack.getCount(),
				RingContent.settings.get().energyPerItem());
		if (given <= 0) {
			return false;
		}
		player.take(entity, given);
		player.awardStat(Stats.ITEM_PICKED_UP.get(stack.getItem()), given);
		player.onItemPickup(entity);
		stack.shrink(given);
		network.fired();
		if (!stack.isEmpty()) {
			return false;
		}
		entity.discard();
		return true;
	}

	private static boolean hasRoom(Player player, ItemStack stack) {
		return player.getInventory().getFreeSlot() >= 0 || player.getInventory().getSlotWithRemainingSpace(stack) >= 0;
	}
}
