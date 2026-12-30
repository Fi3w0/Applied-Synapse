package com.fiw.synapse.stock;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.jetbrains.annotations.Nullable;

import com.fiw.synapse.core.Saturated;
import com.fiw.synapse.machine.NetworkBlockEntity;

import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

import appeng.api.config.Actionable;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEKey;
import appeng.api.stacks.KeyCounter;
import appeng.api.storage.MEStorage;
import appeng.util.Platform;

/**
 * A count per key (items or fluids). Mounted on the network it can be read and extracted from;
 * nothing from outside can insert, only the Stock Keeper itself through {@link #add}.
 */
public final class ItemStore implements MEStorage {
	private final Map<AEKey, Long> counts = new LinkedHashMap<>();
	private final Runnable onChange;
	/** The block that holds this, or null for a store of its own. */
	@Nullable
	private final NetworkBlockEntity owner;

	public ItemStore(Runnable onChange) {
		this.onChange = onChange;
		this.owner = null;
	}

	ItemStore(NetworkBlockEntity owner) {
		this.onChange = owner::setChanged;
		this.owner = owner;
	}

	/** The block is gone and dropped with what was in here: nothing may leave or come in any more. */
	private boolean closed() {
		return owner != null && owner.isRemoved();
	}

	/** Keeps the amount, or drops it in the world when the block was broken in the middle of a move. */
	public void add(AEKey key, long amount) {
		if (amount > 0) {
			putBack(key, amount);
			onChange.run();
		}
	}

	private void putBack(AEKey key, long amount) {
		if (closed()) {
			List<ItemStack> drops = new ArrayList<>();
			key.addDrops(amount, drops, owner.getLevel(), owner.getBlockPos());
			Platform.spawnDrops(owner.getLevel(), owner.getBlockPos(), drops);
		} else {
			counts.merge(key, amount, Saturated::add);
		}
	}

	public long remove(AEKey key, long amount, Actionable mode) {
		if (amount <= 0 || closed()) {
			return 0;
		}
		long held = counts.getOrDefault(key, 0L);
		long taken = Math.min(held, amount);
		if (taken > 0 && mode == Actionable.MODULATE) {
			if (taken == held) {
				counts.remove(key);
			} else {
				counts.put(key, held - taken);
			}
			onChange.run();
		}
		return taken;
	}

	/**
	 * Moves out as much as the target takes. False when it took nothing. Each entry leaves before it is
	 * offered: an insert that breaks the block drops it with what is still in here.
	 */
	boolean moveTo(MEStorage target, IActionSource source) {
		boolean moved = false;
		for (StoredContents.Entry entry : entries()) {
			if (closed()) {
				break;
			}
			counts.remove(entry.key());
			long offered = entry.amount();
			long inserted = com.fiw.synapse.Numbers.clamp(target.insert(entry.key(), offered, Actionable.MODULATE, source), 0, offered);
			moved |= inserted > 0;
			if (inserted < offered) {
				putBack(entry.key(), offered - inserted);
			}
		}
		if (moved) {
			onChange.run();
		}
		return moved;
	}

	public long count(AEKey key) {
		return counts.getOrDefault(key, 0L);
	}

	public boolean isEmpty() {
		return counts.isEmpty();
	}

	/** Sum of all stored amounts without copying entries. */
	long totalAmount() {
		long sum = 0;
		for (long value : counts.values()) {
			sum = Saturated.add(sum, value);
		}
		return sum;
	}

	/** Combines multiple stores and entry lists into one snapshot for block-drop preservation. */
	static StoredContents combine(ItemStore first, ItemStore second, List<StoredContents.Entry> extra) {
		ItemStore all = new ItemStore(() -> {
		});
		first.counts.forEach(all::add);
		second.counts.forEach(all::add);
		extra.forEach(entry -> all.add(entry.key(), entry.amount()));
		return all.isEmpty() ? null : new StoredContents(all.entries());
	}

	public List<StoredContents.Entry> entries() {
		List<StoredContents.Entry> entries = new ArrayList<>();
		counts.forEach((key, amount) -> entries.add(new StoredContents.Entry(key, amount)));
		return entries;
	}

	public void load(Iterable<StoredContents.Entry> entries) {
		counts.clear();
		for (StoredContents.Entry entry : entries) {
			// Saved data may be edited or broken: nothing at or below zero, no wrap past the largest long.
			if (entry.amount() > 0) {
				counts.merge(entry.key(), entry.amount(), Saturated::add);
			}
		}
	}

	@Override
	public long extract(AEKey what, long amount, Actionable mode, IActionSource source) {
		return owner == null || owner.keepsChanges() ? remove(what, amount, mode) : 0;
	}

	@Override
	public void getAvailableStacks(KeyCounter out) {
		counts.forEach(out::add);
	}

	@Override
	public Component getDescription() {
		return Component.translatable("block.applied_synapse.me_stock_keeper");
	}
}
