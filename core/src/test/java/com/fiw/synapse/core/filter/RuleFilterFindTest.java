package com.fiw.synapse.core.filter;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;

import org.junit.jupiter.api.Test;

/** An edit names the rule its player saw, wherever another player has moved it since. */
class RuleFilterFindTest {
	private static final Rule IRON = Rule.of(RuleKind.ITEM, "minecraft:iron_ingot", true);
	private static final Rule GOLD = Rule.of(RuleKind.ITEM, "minecraft:gold_ingot", true);

	@Test
	void followsAMovedRule() {
		RuleFilter filter = new RuleFilter(List.of(GOLD, IRON), false);
		assertEquals(1, filter.find(0, IRON));
		assertEquals(0, filter.find(99, GOLD));
		assertEquals(0, filter.find(-1, GOLD));
	}

	@Test
	void aChangedOrRemovedRuleIsGone() {
		RuleFilter filter = new RuleFilter(List.of(GOLD), false);
		assertEquals(-1, filter.find(0, IRON));
		assertEquals(-1, filter.find(0, GOLD.withAllow(false)));
	}

	/** Old cards and commands can hold a rule twice: the row then says which one was meant. */
	@Test
	void theRowTellsTwinsApart() {
		RuleFilter filter = new RuleFilter(List.of(IRON, GOLD, IRON), false);
		assertEquals(2, filter.find(2, IRON));
		assertEquals(0, filter.find(1, IRON));
	}
}
