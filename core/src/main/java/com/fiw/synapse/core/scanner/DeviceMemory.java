package com.fiw.synapse.core.scanner;

import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.function.Predicate;

/**
 * What one network looked like at the last scan. AE2 drops a device from its network when the
 * device's chunk unloads, so the network alone cannot show it. The scanner remembers where it
 * last saw each device: one that is gone while its chunk is unloaded is reported as unloaded;
 * one that is gone from a loaded chunk was removed and is forgotten.
 *
 * @param <P> a device position (block and dimension)
 */
public final class DeviceMemory<P> {
	private final Set<P> seen = new LinkedHashSet<>();
	private final Set<P> unloaded = new LinkedHashSet<>();
	private boolean remembersAll;

	/**
	 * Records one scan and returns the devices now taken as unloaded.
	 *
	 * @param present devices on the network now
	 * @param loaded  whether a position's chunk is loaded
	 * @param limit   most positions remembered in total; past it, new ones are not remembered
	 */
	public Set<P> update(Collection<P> present, Predicate<P> loaded, int limit) {
		for (P gone : seen) {
			if (!present.contains(gone) && !loaded.test(gone) && unloaded.size() < limit) {
				unloaded.add(gone);
			}
		}
		unloaded.removeIf(p -> present.contains(p) || loaded.test(p));
		seen.clear();
		remembersAll = true;
		for (P p : present) {
			if (seen.size() + unloaded.size() >= limit) {
				remembersAll = false;
				break;
			}
			seen.add(p);
		}
		return result();
	}

	/** Whether the last scan was within the limit, so that {@link #updateUnchanged} may follow it. */
	public boolean remembersAll() {
		return remembersAll;
	}

	/** Records a scan that found the same devices as the last one, without going through them. */
	public Set<P> updateUnchanged(Predicate<P> loaded) {
		unloaded.removeIf(loaded);
		return result();
	}

	private Set<P> result() {
		return unloaded.isEmpty() ? Set.of() : Set.copyOf(unloaded);
	}
}
