package com.fiw.synapse.core.security;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import com.fiw.synapse.core.Saturated;

/**
 * Daily take limits of a Community Terminal: one per item and one in total, per player. A
 * limit of 0 means none. Limits count units (items, or buckets for fluids); usage resets when
 * the day changes.
 *
 * @param <K> what is taken
 */
public final class DailyLimits<K> {
	public static final long MAX_LIMIT = 9_999_999;

	/**
	 * @param perItem units of one item per player and day
	 * @param total   units of everything per player and day
	 */
	public record Limits(long perItem, long total) {
		public static final Limits NONE = new Limits(0, 0);

		public Limits {
			perItem = Math.max(0, Math.min(MAX_LIMIT, perItem));
			total = Math.max(0, Math.min(MAX_LIMIT, total));
		}

		public boolean any() {
			return perItem > 0 || total > 0;
		}
	}

	/** What one player took on one day: amounts per key, and units in total. */
	public record Usage<K>(long day, long totalUnits, Map<K, Long> amounts) {
		/** Negative numbers, from a broken save, count as nothing taken. */
		public Usage {
			totalUnits = Math.max(0, totalUnits);
			Map<K, Long> taken = new HashMap<>(amounts);
			taken.values().removeIf(amount -> amount <= 0);
			amounts = Map.copyOf(taken);
		}
	}

	private final Map<UUID, Usage<K>> usage = new HashMap<>();

	/**
	 * How much of {@code amount} the player may still take today.
	 *
	 * @param unitSize the key's amount per unit (1 for items, one bucket for fluids)
	 */
	public long allowed(UUID player, K key, long amount, long unitSize, long day, Limits limits) {
		if (amount <= 0) {
			return 0;
		}
		Usage<K> today = today(player, day);
		long allowed = amount;
		if (limits.perItem() > 0) {
			long used = today.amounts().getOrDefault(key, 0L);
			allowed = Math.min(allowed, Math.max(0, Saturated.times(limits.perItem(), unitSize) - used));
		}
		if (limits.total() > 0) {
			long unitsLeft = Math.max(0, limits.total() - today.totalUnits());
			allowed = Math.min(allowed, Saturated.times(unitsLeft, unitSize));
		}
		return allowed;
	}

	/** Counts what the player really took. */
	public void record(UUID player, K key, long amount, long unitSize, long day) {
		if (amount <= 0) {
			return;
		}
		Usage<K> today = today(player, day);
		usage.values().removeIf(used -> used.day() != day);
		Map<K, Long> amounts = new HashMap<>(today.amounts());
		amounts.merge(key, amount, Saturated::add);
		long units = (amount - 1) / Math.max(1, unitSize) + 1;
		usage.put(player, new Usage<>(day, Saturated.add(today.totalUnits(), units), amounts));
	}

	/** Units the player took today in total. */
	public long totalToday(UUID player, long day) {
		return today(player, day).totalUnits();
	}

	/** Saved form. Other days are dropped on the next record or load. */
	public Map<UUID, Usage<K>> snapshot() {
		return Map.copyOf(usage);
	}

	public void load(Map<UUID, Usage<K>> saved, long day) {
		usage.clear();
		saved.forEach((player, used) -> {
			if (used.day() == day) {
				usage.put(player, used);
			}
		});
	}

	private Usage<K> today(UUID player, long day) {
		Usage<K> used = usage.get(player);
		if (used == null || used.day() != day) {
			return new Usage<>(day, 0, Map.of());
		}
		return used;
	}
}
