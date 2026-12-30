package com.fiw.synapse.ring;

import com.fiw.synapse.ring.terminal.RingTerminal;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

import org.jetbrains.annotations.Nullable;

import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/** Finds worn rings and other worn items across the ring slot and Curios. */
public final class Rings {
	private Rings() {
	}

	/** The ring that works for the player: the one in the ring slot, else the first Curios ring. */
	@Nullable
	public static WornStack worn(Player player) {
		RingTerminal.settle(player);
		return unsettled(player);
	}

	/** The same ring to look at only, often, and not to change. Empty when none is worn. */
	public static ItemStack peek(Player player) {
		ItemStack slot = RingContent.slot.get(player);
		if (MeRingItem.isRing(slot)) {
			return slot;
		}
		WornStack worn = unsettled(player);
		return worn == null ? ItemStack.EMPTY : worn.stack();
	}

	/** {@link #worn} without what the terminal in the ring has changed since. */
	@Nullable
	public static WornStack unsettled(Player player) {
		for (WornItems place : RingContent.wornItems) {
			List<WornStack> found = place.find(player, MeRingItem::isRing);
			if (!found.isEmpty()) {
				return found.getFirst();
			}
		}
		return null;
	}

	/** Every worn stack that matches, from every place. */
	public static List<WornStack> all(Player player, Predicate<ItemStack> which) {
		List<WornStack> found = new ArrayList<>();
		for (WornItems place : RingContent.wornItems) {
			found.addAll(place.find(player, which));
		}
		return found;
	}
}
