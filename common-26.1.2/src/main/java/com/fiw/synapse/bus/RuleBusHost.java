package com.fiw.synapse.bus;

import com.fiw.synapse.card.CardHost;
import com.fiw.synapse.filter.KeyRuleFilter;

import appeng.api.stacks.AEKey;
import appeng.api.util.IConfigurableObject;

/** What the Rule bus screen shows about any of the three buses. */
public interface RuleBusHost extends CardHost, IConfigurableObject {
	/** The installed Rule Filter, or null. */
	KeyRuleFilter installedFilter();

	/** N of the installed Regulator Card, or -1. */
	long regulatorLimit();

	/** The last key moved since the bus was loaded, or null. */
	AEKey lastMovedKey();

	/** How much of it, in the key's own units. */
	long lastMovedAmount();
}
