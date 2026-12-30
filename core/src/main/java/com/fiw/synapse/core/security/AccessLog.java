package com.fiw.synapse.core.security;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.List;
import java.util.UUID;
import java.util.function.IntSupplier;
import java.util.function.LongSupplier;

/**
 * The newest lines of an access log, kept in memory and saved with the block or part that
 * holds them. A take or insert repeating the newest line within the merge window adds to it,
 * so a shift-click of many stacks reads as one line.
 *
 * @param <K> what was moved
 */
public final class AccessLog<K> {
	private final IntSupplier capacity;
	private final LongSupplier mergeMillis;
	private final Deque<LogEntry<K>> lines = new ArrayDeque<>();
	private int version;

	public AccessLog(int capacity, long mergeMillis) {
		this(() -> capacity, () -> mergeMillis);
	}

	/** Asks for both numbers each time, so a changed setting counts for a log that is already there. */
	public AccessLog(IntSupplier capacity, LongSupplier mergeMillis) {
		this.capacity = capacity;
		this.mergeMillis = mergeMillis;
	}

	public void add(LogEntry<K> entry) {
		LogEntry<K> newest = lines.peekFirst();
		if (newest != null && newest.mergesWith(entry) && near(newest.time(), entry.time(), mergeMillis.getAsLong())) {
			lines.pollFirst();
			lines.addFirst(newest.plus(entry.amount(), Math.max(newest.time(), entry.time())));
		} else {
			lines.addFirst(entry);
			while (lines.size() > Math.max(1, capacity.getAsInt())) {
				lines.pollLast();
			}
		}
		version++;
	}

	/** Marks a crafting line finished or cancelled. Returns false when the line is gone. */
	public boolean setCraftState(UUID craftId, LogEntry.CraftState state) {
		List<LogEntry<K>> copy = new ArrayList<>(lines);
		for (int i = 0; i < copy.size(); i++) {
			LogEntry<K> line = copy.get(i);
			if (craftId.equals(line.craftId())) {
				copy.set(i, line.withState(state));
				lines.clear();
				lines.addAll(copy);
				version++;
				return true;
			}
		}
		return false;
	}

	/** Newest first. */
	public List<LogEntry<K>> lines() {
		return List.copyOf(lines);
	}

	/** The first of them, newest first. */
	public List<LogEntry<K>> newest(int most) {
		List<LogEntry<K>> newest = new ArrayList<>(Math.min(most, lines.size()));
		for (LogEntry<K> line : lines) {
			if (newest.size() >= most) {
				break;
			}
			newest.add(line);
		}
		return Collections.unmodifiableList(newest);
	}

	/** Replaces the contents with saved lines, newest first, cut to the capacity. */
	public void load(List<LogEntry<K>> saved) {
		lines.clear();
		int most = Math.max(1, capacity.getAsInt());
		for (LogEntry<K> line : saved) {
			if (lines.size() >= most) {
				break;
			}
			lines.addLast(line);
		}
		version++;
	}

	/** Changes on every add, state change or load, so a screen knows when to refresh. */
	public int version() {
		return version;
	}

	/**
	 * Merges a batch of raw actions the same way, keeping their order. Used before lines go to
	 * the log file, so the file and the screen read alike.
	 */
	public static <K> List<LogEntry<K>> merge(List<LogEntry<K>> raw, long mergeMillis) {
		List<LogEntry<K>> out = new ArrayList<>(raw.size());
		for (LogEntry<K> entry : raw) {
			int last = out.size() - 1;
			if (last >= 0 && out.get(last).mergesWith(entry) && near(out.get(last).time(), entry.time(), mergeMillis)) {
				LogEntry<K> previous = out.get(last);
				out.set(last, previous.plus(entry.amount(), Math.max(previous.time(), entry.time())));
			} else {
				out.add(entry);
			}
		}
		return out;
	}

	/** Both ways, for a clock that was set back. A gap past the largest long wraps below zero. */
	private static boolean near(long a, long b, long millis) {
		long gap = Math.max(a, b) - Math.min(a, b);
		return gap >= 0 && gap <= millis;
	}
}
