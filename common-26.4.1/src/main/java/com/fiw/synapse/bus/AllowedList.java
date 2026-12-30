package com.fiw.synapse.bus;

import org.jetbrains.annotations.Nullable;

import com.fiw.synapse.core.Saturated;
import com.fiw.synapse.filter.KeyRuleFilter;

import appeng.api.stacks.KeyCounter;
import appeng.api.storage.MEStorage;

/**
 * What the rules let through of an inventory's list, kept while neither changes. On a network with a level
 * emitter AE2 asks every storage for its list on every tick, and mostly nothing moved since the last one.
 */
final class AllowedList {
	private final ScratchCounter scratch = new ScratchCounter();
	@Nullable
	private KeyCounter kept;
	@Nullable
	private MEStorage inventory;
	@Nullable
	private KeyRuleFilter rules;
	private int tagVersion;
	private long built;

	/** How many times the rules went over a whole list (for tests and diagnostics). */
	long builtCount() {
		return built;
	}

	/** The contents changed, or may have. */
	void changed() {
		inventory = null;
		kept = null;
	}

	/** Adds what the rules allow. The caller tells of every change to the contents through {@link #changed}. */
	void addKept(MEStorage from, KeyRuleFilter by, KeyCounter out) {
		int tags = KeyRuleFilter.tagVersion();
		if (from != inventory || by != rules || tags != tagVersion) {
			inventory = from;
			rules = by;
			tagVersion = tags;
			kept = null;
			// An inventory at work changes again before the next look: keeping this list would be for nothing.
			addNow(from, by, out);
			return;
		}
		if (kept == null) {
			kept = new KeyCounter();
			addNow(from, by, kept);
		}
		out.addAll(kept);
	}

	/** Adds what the rules allow of an inventory that does not tell when it changes. */
	void addNow(MEStorage from, KeyRuleFilter by, KeyCounter out) {
		built++;
		KeyCounter held = scratch.empty();
		from.getAvailableStacks(held);
		for (var entry : held) {
			if (by.allows(entry.getKey())) {
				out.add(entry.getKey(), Saturated.wrapped(entry.getLongValue()));
			}
		}
	}
}
