package com.fiw.synapse.core.scanner;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;

/**
 * How long a condition has held for each device, across scans: a pattern provider that has not
 * pushed, a Rule bus holding items back. A device that drops out of the set starts again at 0.
 *
 * @param <P> a device position
 */
public final class HeldTimer<P> {
	private final Map<P, Long> ticks = new HashMap<>();

	/** Records one scan: the devices where the condition holds now, and the ticks since the last scan. */
	public void update(Set<P> holding, long elapsedTicks) {
		ticks.keySet().retainAll(holding);
		for (P p : holding) {
			ticks.merge(p, 0L, (old, zero) -> old + elapsedTicks);
		}
	}

	/** Ticks the condition has held at {@code p}, 0 if it does not hold. */
	public long held(P p) {
		return ticks.getOrDefault(p, 0L);
	}
}
