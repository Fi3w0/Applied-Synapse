package com.fiw.synapse.bus;

import java.util.HashMap;
import java.util.Map;
import java.util.function.LongSupplier;

import com.fiw.synapse.core.Saturated;

import appeng.api.stacks.AEKey;
import appeng.api.stacks.KeyCounter;
import appeng.api.storage.MEStorage;

/**
 * How many of a key a faced network lists. Asking what can be taken out is cheap; the list, of the whole
 * network, is only needed for what cannot. That part is remembered for the rest of the tick, unless less can
 * be taken out than expected: then some of it may have become a part that cannot, and the network is listed
 * again. What others add in the same tick where nothing comes out counts from the next tick on.
 */
final class NetworkCount {
	private static final class Seen {
		private long hidden;
		private long available;
	}

	private final LongSupplier clock;
	private final Map<AEKey, Seen> seen = new HashMap<>();
	private final ScratchCounter scratch = new ScratchCounter();
	private MEStorage network;
	private long time;

	NetworkCount(LongSupplier clock) {
		this.clock = clock;
	}

	/** @param available how many can be taken out right now */
	long of(AEKey what, MEStorage from, long available) {
		long now = clock.getAsLong();
		if (now != time || from != network) {
			seen.clear();
			time = now;
			network = from;
		}
		Seen known = seen.get(what);
		if (known == null || available < known.available) {
			known = new Seen();
			known.hidden = Math.max(0, listed(what, from) - available);
			seen.put(what, known);
		}
		known.available = available;
		return Saturated.add(available, known.hidden);
	}

	/** The bus put some in, which can be taken out again as far as it knows. */
	void added(AEKey what, long amount) {
		Seen known = seen.get(what);
		if (known != null) {
			known.available = Saturated.add(known.available, amount);
		}
	}

	private long listed(AEKey what, MEStorage from) {
		KeyCounter all = scratch.empty();
		from.getAvailableStacks(all);
		return Saturated.wrapped(all.get(what));
	}
}
