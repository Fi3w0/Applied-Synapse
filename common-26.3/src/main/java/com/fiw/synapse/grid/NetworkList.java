package com.fiw.synapse.grid;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

import appeng.api.networking.IGrid;
import appeng.api.stacks.AEKey;
import appeng.api.stacks.KeyCounter;

import org.jetbrains.annotations.Nullable;

/**
 * The list of what a network holds, up to a few ticks old. AE2 makes that list anew on the first question
 * of each tick, which on a large network is most of what an idle device costs. Devices that only look
 * whether there is something for them share one list instead. Amounts in it may be out of date, so a real
 * extract has to follow.
 */
public final class NetworkList {
	/** AE2 fills the same counter each time, so what is kept here is never older than AE2's own list. */
	private record Seen(KeyCounter list, long time) {
	}

	/** The kinds in a list, in its order. */
	private static final class Kinds {
		private final List<AEKey> keys = new ArrayList<>();
		@Nullable
		private Seen checked;
		private long version;
	}

	private static final Map<IGrid, Seen> SEEN = new WeakHashMap<>();
	private static final Map<IGrid, Kinds> KINDS = new WeakHashMap<>();
	private static long versions;

	/** @param maxAge how many ticks old the list may be; 0 asks AE2 for the current one */
	public static KeyCounter of(IGrid grid, long gameTime, int maxAge) {
		Seen seen = SEEN.get(grid);
		if (seen != null && gameTime >= seen.time() && gameTime - seen.time() < maxAge) {
			return seen.list();
		}
		KeyCounter list = grid.getStorageService().getCachedInventory();
		SEEN.put(grid, new Seen(list, gameTime));
		return list;
	}

	/**
	 * A number that stays the same while the list {@link #of} last returned names the same kinds, whatever
	 * their amounts. No two networks share one. The list is gone over once, however many devices ask.
	 */
	public static long kindsVersion(IGrid grid) {
		Seen seen = SEEN.get(grid);
		if (seen == null) {
			return -1;
		}
		Kinds kinds = KINDS.computeIfAbsent(grid, any -> new Kinds());
		// Many buses may ask in the same tick, each with a list of its own; once is enough.
		if (kinds.checked == null || kinds.checked.time() != seen.time()) {
			kinds.checked = seen;
			if (kinds.version == 0 || !same(kinds.keys, seen.list())) {
				kinds.keys.clear();
				seen.list().forEach(entry -> kinds.keys.add(entry.getKey()));
				kinds.version = ++versions;
			}
		}
		return kinds.version;
	}

	/** The kinds in the list {@link #of} last returned, in its order. Not to be changed or kept. */
	public static List<AEKey> kinds(IGrid grid) {
		return kindsVersion(grid) < 0 ? List.of() : KINDS.get(grid).keys;
	}

	private static boolean same(List<AEKey> keys, KeyCounter list) {
		int index = 0;
		for (var entry : list) {
			if (index == keys.size() || !keys.get(index++).equals(entry.getKey())) {
				return false;
			}
		}
		return index == keys.size();
	}

	/** When the list that {@link #of} last returned for this network was made, or -1 before the first. */
	public static long listedAt(IGrid grid) {
		Seen seen = SEEN.get(grid);
		return seen == null ? -1 : seen.time();
	}

	private NetworkList() {
	}
}
