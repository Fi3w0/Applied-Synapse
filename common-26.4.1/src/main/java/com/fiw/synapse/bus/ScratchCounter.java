package com.fiw.synapse.bus;

import appeng.api.stacks.KeyCounter;

/**
 * A counter that is filled and emptied over and over. AE2's counter keeps an empty map for every kind of
 * item it ever held, and each later look walks all of them, so one that lives as long as its bus gets slower
 * with every kind that passes. This one starts anew now and then, and is reused in between.
 */
public final class ScratchCounter {
	private static final int USES = 64;

	private KeyCounter counter = new KeyCounter();
	private int uses;

	/** An empty counter. What an earlier call returned must not be used any more. */
	public KeyCounter empty() {
		if (++uses >= USES) {
			uses = 0;
			counter = new KeyCounter();
		} else {
			counter.clear();
		}
		return counter;
	}
}
