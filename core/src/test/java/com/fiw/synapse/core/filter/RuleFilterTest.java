package com.fiw.synapse.core.filter;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;

class RuleFilterTest {
	private static final FakeKey NETHERITE_CAP = FakeKey.item("minecraft:netherite_helmet", "c:armors");
	private static final FakeKey IRON_CAP = FakeKey.item("minecraft:iron_helmet", "c:armors");
	private static final FakeKey DIRT = FakeKey.item("minecraft:dirt", "minecraft:dirt");

	private static RuleFilter filter(Rule... rules) {
		return new RuleFilter(List.of(rules), false);
	}

	@Test
	void firstMatchDecidesSoOrderMatters() {
		RuleFilter denyFirst = filter(Rule.of(RuleKind.ITEM, "minecraft:netherite_helmet", false),
				Rule.of(RuleKind.TAG, "#c:armors", true));
		assertFalse(denyFirst.allows(NETHERITE_CAP));
		assertTrue(denyFirst.allows(IRON_CAP));
		RuleFilter allowFirst = denyFirst.move(1, -1);
		assertTrue(allowFirst.allows(NETHERITE_CAP));
	}

	@Test
	void noMatchDeniesUnlessInverted() {
		RuleFilter armour = filter(Rule.of(RuleKind.TAG, "#c:armors", true));
		assertFalse(armour.allows(DIRT));
		assertTrue(armour.withInvert(true).allows(DIRT));
		assertFalse(RuleFilter.EMPTY.allows(DIRT));
		assertTrue(RuleFilter.EMPTY.withInvert(true).allows(DIRT));
	}

	@Test
	void eachKindLooksAtItsOwnFact() {
		assertTrue(Rule.of(RuleKind.MOD, "@Minecraft", true).matches(DIRT));
		assertFalse(Rule.of(RuleKind.MOD, "create", true).matches(DIRT));
		assertTrue(Rule.of(RuleKind.ITEM, "dirt", true).matches(DIRT));
		assertTrue(Rule.of(RuleKind.ENCHANTED, "", true).matches(IRON_CAP.asEnchanted()));
		assertFalse(Rule.of(RuleKind.ENCHANTED, "", true).matches(IRON_CAP));
		assertTrue(Rule.of(RuleKind.DAMAGED, "", true).matches(IRON_CAP.asDamaged()));
		assertTrue(Rule.of(RuleKind.UNSTACKABLE, "", true).matches(IRON_CAP.asDamaged()));
		assertFalse(Rule.of(RuleKind.UNSTACKABLE, "", true).matches(DIRT));
		assertTrue(Rule.of(RuleKind.POTION, "", true).matches(DIRT.asPotion()));
		FakeKey named = DIRT.withComponent("minecraft:custom_name");
		assertTrue(Rule.of(RuleKind.COMPONENT, "", true).matches(named));
		assertTrue(Rule.of(RuleKind.COMPONENT, "custom_name", true).matches(named));
		assertFalse(Rule.of(RuleKind.COMPONENT, "minecraft:lore", true).matches(named));
		assertFalse(Rule.of(RuleKind.COMPONENT, "", true).matches(DIRT));
	}

	@Test
	void unreadableRulesNeverMatchAndSayWhy() {
		Rule broken = Rule.of(RuleKind.TAG, "#c:armors &", true);
		assertNotNull(broken.error());
		assertFalse(broken.matches(IRON_CAP));
		Rule negatedBroken = Rule.of(RuleKind.TAG, "!#c:", true);
		assertNotNull(negatedBroken.error());
		assertFalse(negatedBroken.matches(IRON_CAP));
		assertNotNull(Rule.of(RuleKind.MOD, "a:b", true).error());
		assertNotNull(Rule.of(RuleKind.MOD, "bad mod", true).error());
		assertNotNull(Rule.of(RuleKind.ITEM, "  ", true).error());
		assertNotNull(Rule.of(RuleKind.ITEM, ":dirt", true).error());
		assertNotNull(Rule.of(RuleKind.ITEM, "minecraft:", true).error());
		assertNotNull(Rule.of(RuleKind.ITEM, "a:b:c", true).error());
		assertNotNull(Rule.of(RuleKind.COMPONENT, ":custom_name", true).error());
		assertNotNull(Rule.of(RuleKind.COMPONENT, "minecraft:", true).error());
		assertNotNull(Rule.of(RuleKind.COMPONENT, "a:b:c", true).error());
		assertNull(Rule.of(RuleKind.DAMAGED, "", false).error());
	}

	@Test
	void editsReturnNewFiltersAndKeepLimits() {
		RuleFilter one = RuleFilter.EMPTY.add(Rule.of(RuleKind.DAMAGED, "", true));
		assertSame(one, one.add(Rule.of(RuleKind.DAMAGED, "", false)), "a rule that only flips allow is a repeat");
		assertFalse(one.toggleAllow(0).rules().get(0).allow());
		assertEquals(0, one.remove(0).rules().size());
		assertSame(one, one.remove(4));
		assertSame(one, one.move(0, -1));
		RuleFilter full = RuleFilter.EMPTY;
		for (int i = 0; i < RuleFilter.MAX_RULES + 3; i++) {
			full = full.add(Rule.of(RuleKind.ITEM, "minecraft:item_" + i, true));
		}
		assertEquals(RuleFilter.MAX_RULES, full.rules().size());
		assertTrue(full.isFull());
	}

	@Test
	void hasIgnoresAllowOrDeny() {
		RuleFilter filter = RuleFilter.EMPTY.add(Rule.of(RuleKind.MOD, "create", true));
		assertTrue(filter.has(Rule.of(RuleKind.MOD, "create", false)));
		assertFalse(filter.has(Rule.of(RuleKind.MOD, "ae2", true)));
	}

	@Test
	void cleanedTextNeverOutgrowsTheLimit() {
		// Lowercasing U+0130 gives two characters, and a longer text cannot be sent to a client.
		Rule rule = Rule.of(RuleKind.ITEM, "\u0130".repeat(Rule.MAX_TEXT), true);
		assertTrue(rule.text().length() <= Rule.MAX_TEXT, "length " + rule.text().length());
	}

	@Test
	void anUnreadableTextSaysWhyAndWhere() {
		assertReason(RuleSyntaxException.Reason.EMPTY, "", 0, Rule.of(RuleKind.ITEM, " ", true));
		assertReason(RuleSyntaxException.Reason.TAG_MISSING, "", 6, Rule.of(RuleKind.TAG, "#c:a &", true));
		assertReason(RuleSyntaxException.Reason.PARENTHESIS_MISSING, "", 5, Rule.of(RuleKind.TAG, "(#c:a", true));
		assertReason(RuleSyntaxException.Reason.UNEXPECTED, ")", 4, Rule.of(RuleKind.TAG, "#c:a)", true));
		assertReason(RuleSyntaxException.Reason.NAMESPACE_EMPTY, "", 0, Rule.of(RuleKind.ITEM, ":dirt", true));
		assertReason(RuleSyntaxException.Reason.PATH_EMPTY, "", 10, Rule.of(RuleKind.ITEM, "minecraft:", true));
		assertReason(RuleSyntaxException.Reason.COLON_IN_MOD, "", 1, Rule.of(RuleKind.MOD, "a:b", true));
		assertReason(RuleSyntaxException.Reason.UNEXPECTED, " ", 3, Rule.of(RuleKind.MOD, "bad mod", true));
	}

	private static void assertReason(RuleSyntaxException.Reason reason, String detail, int position, Rule rule) {
		assertEquals(reason, rule.error().reason());
		assertEquals(detail, rule.error().detail());
		assertEquals(position, rule.error().position());
	}
}
