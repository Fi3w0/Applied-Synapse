package com.fiw.synapse.bus;

import java.util.ArrayList;
import java.util.List;

import com.fiw.synapse.filter.KeyRuleFilter;
import com.fiw.synapse.grid.NetworkList;

import appeng.api.networking.IGrid;
import appeng.api.stacks.AEKey;
import appeng.api.stacks.KeyCounter;

import org.jetbrains.annotations.Nullable;

/** The kinds on a network that the rules allow, kept until a kind comes or goes, the rules change or the tags load again. */
final class AllowedKinds {
	private final List<AEKey> kept = new ArrayList<>();
	@Nullable
	private KeyRuleFilter rules;
	private int tagVersion;
	private long kinds = -1;
	private long built;

	/** How many times the rules went over a whole list (for tests and diagnostics). */
	long builtCount() {
		return built;
	}

	/** @param list what {@link NetworkList#of} just returned for this network */
	List<AEKey> of(IGrid grid, KeyCounter list, KeyRuleFilter filter) {
		int tags = KeyRuleFilter.tagVersion();
		long version = NetworkList.kindsVersion(grid);
		if (filter != rules || tags != tagVersion || version != kinds) {
			rules = filter;
			tagVersion = tags;
			kinds = version;
			built++;
			kept.clear();
			for (var entry : list) {
				if (filter.allows(entry.getKey())) {
					kept.add(entry.getKey());
				}
			}
		}
		return kept;
	}
}
