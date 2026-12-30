package com.fiw.synapse;

import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Function;

/** Keeps the game going when an add-on this mod adapts to has changed. */
public final class Adapters {
	/**
	 * The adapter's answer. A build of the add-on that moved what the adapter reads gives the other
	 * answer from then on, with one log line, instead of crashing the game.
	 */
	public static <A, R> Function<A, R> orElse(Function<A, R> adapter, Function<A, R> without) {
		AtomicBoolean broken = new AtomicBoolean();
		return asked -> {
			if (!broken.get()) {
				try {
					return adapter.apply(asked);
				} catch (LinkageError e) {
					if (!broken.getAndSet(true)) {
						AppliedSynapse.LOGGER.warn("An add-on changed, going on without its adapter: {}", e.toString());
					}
				}
			}
			return without.apply(asked);
		};
	}

	private Adapters() {
	}
}
