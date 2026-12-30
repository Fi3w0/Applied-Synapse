package com.fiw.synapse.filter;

import com.fiw.synapse.core.filter.RuleFilter;

import it.unimi.dsi.fastutil.objects.Object2BooleanOpenHashMap;
import net.minecraft.world.item.ItemStack;

import appeng.api.stacks.AEKey;

/**
 * A Rule Filter applied to AE keys, with each answer remembered until a datapack reload changes
 * the tags. A bus builds a new one when its cards change.
 * <p>
 * The memory has two halves. Once the newer one is full it becomes the older one, and the older
 * one is dropped; an answer used from there moves over. So at most {@link #MAX_REMEMBERED} are kept,
 * what is in use stays, and a bus that goes through the same keys over and over finds all of them as
 * long as they fit in one half.
 */
public final class KeyRuleFilter {
	public static final int MAX_REMEMBERED = 65536;
	private static final int HALF = MAX_REMEMBERED / 2;

	private static volatile int tagVersion;

	private final RuleFilter filter;
	private Object2BooleanOpenHashMap<AEKey> newer = new Object2BooleanOpenHashMap<>();
	private Object2BooleanOpenHashMap<AEKey> older = new Object2BooleanOpenHashMap<>();
	private int answeredAt = tagVersion;
	private long evaluations;

	public KeyRuleFilter(RuleFilter filter) {
		this.filter = filter;
	}

	/** Number of cache misses evaluated against the rules (for tests and diagnostics). */
	public long evaluations() {
		return evaluations;
	}

	/** The filter on a card stack, or null when the stack is not a Rule Filter. */
	public static KeyRuleFilter of(ItemStack card) {
		return card.is(FilterContent.item.get()) ? new KeyRuleFilter(RuleFilterItem.filter(card)) : null;
	}

	/** Tags were loaded again: every filter forgets its answers. Called by the loader. */
	public static void tagsChanged() {
		tagVersion++;
	}

	/** Changes with every reload of the tags. */
	public static int tagVersion() {
		return tagVersion;
	}

	public RuleFilter rules() {
		return filter;
	}

	public boolean allows(AEKey key) {
		int version = tagVersion;
		if (answeredAt != version) {
			answeredAt = version;
			newer = new Object2BooleanOpenHashMap<>();
			older = new Object2BooleanOpenHashMap<>();
		}
		// A denied key and an unknown one both read as false; only then is a second look needed.
		if (newer.getBoolean(key)) {
			return true;
		}
		if (newer.containsKey(key)) {
			return false;
		}
		boolean allowed;
		if (older.containsKey(key)) {
			allowed = older.getBoolean(key);
		} else {
			evaluations++;
			allowed = filter.allows(new KeyFactsAdapter(key));
		}
		if (newer.size() >= HALF) {
			older = newer;
			newer = new Object2BooleanOpenHashMap<>();
		}
		newer.put(key, allowed);
		return allowed;
	}
}
