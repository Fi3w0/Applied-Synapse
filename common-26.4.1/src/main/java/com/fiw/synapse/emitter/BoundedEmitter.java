package com.fiw.synapse.emitter;

import org.jetbrains.annotations.Nullable;

import appeng.api.stacks.AEKey;

/** A level emitter with a lower and an upper bound, ours or another mod's. */
public interface BoundedEmitter {
	@Nullable
	AEKey watchedKey();

	long lower();

	long upper();

	void setBounds(long lower, long upper);
}
