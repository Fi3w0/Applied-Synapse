package com.fiw.synapse.stock;

import appeng.api.networking.security.IActionSource;
import appeng.api.storage.MEStorage;

/** When a Stock Keeper offers the network what it unpacked: not right after a load, and rarely while it is refused. */
final class OutboxDelivery {
	/** Time a loaded keeper leaves the rest of its network to load before it looks at its rules. */
	private static final int SETTLE_TICKS = 100;
	/** A network that had no room is asked again this much later. */
	private static final int RETRY_TICKS = 20;

	private int settle;
	private int refused;
	private boolean full;

	void loaded() {
		settle = SETTLE_TICKS;
	}

	void pass(int ticks) {
		settle = Math.max(0, settle - ticks);
		refused = Math.max(0, refused - ticks);
	}

	boolean settled() {
		return settle == 0;
	}

	/** True while the network had no room and it is too early to ask again. */
	boolean waitsForRoom() {
		return refused > 0;
	}

	/** The last offer was refused, for all the time until one is taken. */
	boolean isRefused() {
		return full;
	}

	/** Not while settling: a CPU that loads later than its items arrive waits for them for ever. */
	void deliver(ItemStore outbox, MEStorage network, IActionSource source) {
		if (!settled() || waitsForRoom()) {
			return;
		}
		full = !outbox.isEmpty() && !outbox.moveTo(network, source);
		if (full) {
			refused = RETRY_TICKS;
		}
	}

	/** Something new came in, which the network may have room for. */
	void askAgain() {
		refused = 0;
	}
}
