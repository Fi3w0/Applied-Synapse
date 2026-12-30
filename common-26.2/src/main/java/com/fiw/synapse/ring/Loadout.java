package com.fiw.synapse.ring;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.component.BundleContents;

import appeng.api.config.FuzzyMode;
import appeng.api.stacks.AEItemKey;
import appeng.api.storage.cells.ICellWorkbenchItem;

/**
 * Loadout card: remembers a hotbar and fills it up again from the network. Slots that hold something
 * else by now are left alone.
 */
public final class Loadout {
	private static final String KEY = "ring.applied_synapse.loadout.";

	private Loadout() {
	}

	/** Remembers the hotbar as it is, and answers how many slots that were. */
	public static Component save(Player player) {
		WornStack worn = Rings.worn(player);
		if (worn == null) {
			return RingNetwork.whyNot(player);
		}
		if (!MeRingItem.active(worn.stack(), RingCard.LOADOUT)) {
			return QuickDeposit.unavailable(worn.stack(), RingCard.LOADOUT);
		}
		List<LoadoutSlot> slots = new ArrayList<>();
		for (int slot = 0; slot < LoadoutSlot.MAX; slot++) {
			ItemStack stack = player.getInventory().getItem(slot);
			if (!stack.isEmpty() && canRemember(stack)) {
				slots.add(new LoadoutSlot(slot, ItemStackTemplate.fromNonEmptyStack(stack)));
			}
		}
		worn.stack().set(RingContent.loadout.get(), List.copyOf(slots));
		worn.save();
		return Component.translatable(KEY + "saved", slots.size());
	}

	/** Not what holds other items: the ring would carry a copy of all that in its own data. */
	private static boolean canRemember(ItemStack stack) {
		return stack.canFitInsideContainerItems() && !MeRingItem.isRing(stack)
				&& !(stack.getItem() instanceof ICellWorkbenchItem)
				&& stack.getOrDefault(DataComponents.BUNDLE_CONTENTS, BundleContents.EMPTY).isEmpty();
	}

	/** Fills the hotbar up to what was saved, and answers with what happened or why nothing did. */
	public static Component refill(Player player) {
		RingNetwork network = RingNetwork.connect(player);
		if (network == null) {
			return RingNetwork.whyNot(player);
		}
		ItemStack ring = network.ring().stack();
		if (!network.active(RingCard.LOADOUT)) {
			return QuickDeposit.unavailable(ring, RingCard.LOADOUT);
		}
		List<LoadoutSlot> slots = ring.getOrDefault(RingContent.loadout.get(), List.of());
		if (slots.isEmpty()) {
			return Component.translatable(KEY + "none");
		}
		long moved = 0;
		Component missing = null;
		for (LoadoutSlot saved : slots) {
			ItemStack wanted = saved.item().create();
			ItemStack held = player.getInventory().getItem(saved.slot());
			int room = Math.min(wanted.getCount(), wanted.getMaxStackSize()) - held.getCount();
			if (wanted.isEmpty() || room <= 0 || !held.isEmpty() && !ItemStack.isSameItemSameComponents(held, wanted)) {
				continue;
			}
			int taken = fill(network, saved.slot(), wanted, room);
			moved += taken;
			if (taken < room && missing == null) {
				missing = wanted.getHoverName();
			}
		}
		if (moved > 0) {
			player.getInventory().setChanged();
			network.fired();
		}
		if (missing != null) {
			return Component.translatable(KEY + "missing", missing);
		}
		return moved > 0 ? Component.translatable(KEY + "refilled", moved) : Component.translatable(KEY + "full");
	}

	/** Returns how many items went into the slot. */
	private static int fill(RingNetwork network, int slot, ItemStack wanted, int room) {
		var inventory = network.player().getInventory();
		double energyEach = RingContent.settings.get().energyPerItem();
		AEItemKey key = AEItemKey.of(wanted);
		int taken = (int) network.take(key, room, energyEach);
		if (taken == 0 && wanted.isDamageableItem()) {
			// The same tool, more or less worn than when it was saved.
			for (var entry : network.grid().getStorageService().getCachedInventory().findFuzzy(key, FuzzyMode.IGNORE_ALL)) {
				if (entry.getKey() instanceof AEItemKey other && sameButWorn(other, wanted)
						&& network.take(other, 1, energyEach) == 1) {
					key = other;
					taken = 1;
					break;
				}
			}
		}
		if (taken > 0) {
			ItemStack held = inventory.getItem(slot);
			inventory.setItem(slot, key.toStack(held.getCount() + taken));
		}
		return taken;
	}

	private static boolean sameButWorn(AEItemKey key, ItemStack wanted) {
		return ItemStack.isSameItem(key.toStack(), wanted)
				&& ItemStack.matchesIgnoringComponents(key.toStack(wanted.getCount()), wanted,
						type -> type == DataComponents.DAMAGE);
	}
}
