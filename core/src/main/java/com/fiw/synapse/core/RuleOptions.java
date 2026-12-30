package com.fiw.synapse.core;

/**
 * The extra settings of one Stock Keeper rule.
 *
 * @param refill    keep the target topped up from compressed items
 * @param craft     autocraft what neither loose nor compressed items cover
 * @param max       most of the item (loose plus compressed) on the network, 0 for no maximum
 * @param voidExtra destroy what is above the maximum instead of exporting it
 */
public record RuleOptions(boolean refill, boolean craft, int max, boolean voidExtra) {
	public static final RuleOptions NONE = new RuleOptions(false, false, 0, false);

	public RuleOptions {
		max = Math.max(0, max);
	}

	public RuleOptions withRefill(boolean value) {
		return new RuleOptions(value, craft, max, voidExtra);
	}

	public RuleOptions withCraft(boolean value) {
		return new RuleOptions(refill, value, max, voidExtra);
	}

	public RuleOptions withMax(int value) {
		return new RuleOptions(refill, craft, value, voidExtra);
	}

	public RuleOptions withVoidExtra(boolean value) {
		return new RuleOptions(refill, craft, max, value);
	}

	/** The three switches as bits, for the screen. */
	public int flags() {
		return (refill ? 1 : 0) | (craft ? 2 : 0) | (voidExtra ? 4 : 0);
	}

	public static RuleOptions of(int flags, int max) {
		return new RuleOptions((flags & 1) != 0, (flags & 2) != 0, max, (flags & 4) != 0);
	}
}
