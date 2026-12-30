package com.fiw.synapse.bus;

import java.util.Collection;
import java.util.function.Supplier;

import org.jetbrains.annotations.Nullable;

import com.fiw.synapse.core.Saturated;

import appeng.api.config.Actionable;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEKey;
import appeng.api.stacks.KeyCounter;
import appeng.api.storage.MEStorage;

/** Tells an import bus with nothing to do from one whose network takes none of what is waiting. */
public final class ImportRefusal {
	/** Kinds tried per check. Past that the bus is not called stuck, since the rest was not looked at. */
	private static final int MAX_KEYS = 128;

	private ImportRefusal() {
	}

	/**
	 * The first waiting key when the network accepts none of them, or null when nothing waits or
	 * at least one key can still go in.
	 *
	 * @param spare how much of a key the bus would take, given how much is there; 0 leaves it alone
	 */
	@Nullable
	public static AEKey find(Collection<MEStorage> sources, MEStorage network, Spare spare, IActionSource source) {
		return find(sources, network, () -> spare, source, new ScratchCounter());
	}

	/**
	 * Reuses {@code scratch} and only constructs the {@link Spare} predicate once a source actually
	 * holds at least one waiting stack.
	 */
	@Nullable
	public static AEKey find(Collection<MEStorage> sources, MEStorage network, Supplier<Spare> spareSupplier,
			IActionSource source, ScratchCounter scratch) {
		AEKey refused = null;
		Spare spare = null;
		int tried = 0;
		for (MEStorage from : sources) {
			KeyCounter held = scratch.empty();
			from.getAvailableStacks(held);
			if (held.isEmpty()) {
				continue;
			}
			if (spare == null) {
				spare = spareSupplier.get();
			}
			for (var entry : held) {
				AEKey key = entry.getKey();
				long present = Saturated.wrapped(entry.getLongValue());
				long amount = Math.min(spare.of(key, present), key.getAmountPerOperation());
				if (amount <= 0) {
					continue;
				}
				if (++tried > MAX_KEYS || network.insert(key, amount, Actionable.SIMULATE, source) > 0) {
					return null;
				}
				if (refused == null) {
					refused = key;
				}
			}
		}
		return refused;
	}

	/** How much of a key a bus would take out of the {@code present} amount. */
	@FunctionalInterface
	public interface Spare {
		long of(AEKey key, long present);
	}
}
