package com.fiw.synapse.bus;

import java.util.HashSet;
import java.util.Set;

import appeng.api.stacks.AEKey;
import appeng.api.stacks.KeyCounter;
import appeng.api.storage.MEStorage;

/**
 * The keys an inventory just refused, so a full chest is not offered the whole network again on
 * every operation. Forgotten when the contents change, when the bus is told of a change next to
 * it, and after {@link #MAX_AGE} ticks for inventories that change their mind on their own.
 */
public final class Refusals {
	public static final int MAX_AGE = 200;

	private final Set<AEKey> refused = new HashSet<>();
	/** What the inventory held at the first refusal. */
	private KeyCounter contents = new KeyCounter();
	private final ScratchCounter spare = new ScratchCounter();
	private long since;
	private long now;

	/**
	 * Call before an operation. Returns what the inventory holds now, valid until the next call. It
	 * is only read, and else empty, when {@code needed} or when there are refusals to check.
	 */
	public KeyCounter begin(Iterable<MEStorage> inventory, long gameTime, boolean needed) {
		now = gameTime;
		KeyCounter held = spare.empty();
		if (needed || !refused.isEmpty()) {
			read(inventory, held);
		}
		if (refused.isEmpty() || gameTime - since >= MAX_AGE || gameTime < since || !same(contents, held)) {
			refused.clear();
		}
		return held;
	}

	/** Remembers a refusal, and with the first one what the inventory holds. */
	public void add(AEKey key, Iterable<MEStorage> inventory) {
		if (refused.isEmpty()) {
			since = now;
			contents = new KeyCounter();
			read(inventory, contents);
		}
		refused.add(key);
	}

	private static void read(Iterable<MEStorage> inventory, KeyCounter into) {
		for (MEStorage storage : inventory) {
			storage.getAvailableStacks(into);
		}
	}

	public boolean contains(AEKey key) {
		return refused.contains(key);
	}

	public void clear() {
		refused.clear();
	}

	private static boolean same(KeyCounter a, KeyCounter b) {
		if (a.size() != b.size()) {
			return false;
		}
		for (var entry : a) {
			if (b.get(entry.getKey()) != entry.getLongValue()) {
				return false;
			}
		}
		return true;
	}
}
