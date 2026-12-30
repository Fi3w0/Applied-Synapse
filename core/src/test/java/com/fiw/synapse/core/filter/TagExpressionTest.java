package com.fiw.synapse.core.filter;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;

class TagExpressionTest {
	private static final FakeKey LEATHER_CAP = FakeKey.item("minecraft:leather_helmet", "c:armors",
			"c:armors/leather", "minecraft:head_armor");
	private static final FakeKey DIAMOND_CAP = FakeKey.item("minecraft:diamond_helmet", "c:armors",
			"minecraft:head_armor");
	private static final FakeKey INGOT = FakeKey.item("minecraft:iron_ingot", "c:ingots", "c:ingots/iron");

	private static boolean matches(String text, FakeKey key) throws RuleSyntaxException {
		return TagExpression.parse(text).matches(key);
	}

	@Test
	void singleTagWithOrWithoutHash() throws RuleSyntaxException {
		assertTrue(matches("#c:armors", DIAMOND_CAP));
		assertTrue(matches("c:armors", DIAMOND_CAP));
		assertFalse(matches("#c:armors", INGOT));
	}

	@Test
	void missingNamespaceMeansMinecraft() throws RuleSyntaxException {
		assertTrue(matches("#head_armor", DIAMOND_CAP));
	}

	@Test
	void notBindsTighterThanAndThanOr() throws RuleSyntaxException {
		assertTrue(matches("#c:armors & !#c:armors/leather", DIAMOND_CAP));
		assertFalse(matches("#c:armors & !#c:armors/leather", LEATHER_CAP));
		assertTrue(matches("#c:ingots | #c:armors & !#c:armors/leather", INGOT));
		assertFalse(matches("(#c:ingots | #c:armors) & !#c:armors/leather", LEATHER_CAP));
	}

	@Test
	void wildcardMatchesAnyTag() throws RuleSyntaxException {
		assertTrue(matches("#c:ingots/*", INGOT));
		assertTrue(matches("#c:*/leather", LEATHER_CAP));
		assertFalse(matches("#c:*/leather", DIAMOND_CAP));
		assertTrue(matches("*:*", INGOT));
		assertTrue(matches("*:ingots", INGOT));
		assertTrue(matches("#*", DIAMOND_CAP));
		assertFalse(matches("#*", INGOT));
	}

	@Test
	void nestedParenthesesAndDoubleNegation() throws RuleSyntaxException {
		assertTrue(matches("((#c:ingots))", INGOT));
		assertTrue(matches("!!#c:ingots", INGOT));
		assertFalse(matches("!!!#c:ingots", INGOT));
		assertTrue(matches("!(!#c:armors | #c:armors/leather)", DIAMOND_CAP));
		assertFalse(matches("!(!#c:armors | #c:armors/leather)", LEATHER_CAP));
	}

	@Test
	void adversarialWildcardDoesNotBacktrack() throws RuleSyntaxException {
		StringBuilder pattern = new StringBuilder("minecraft:");
		for (int i = 0; i < 25; i++) {
			pattern.append("a*");
		}
		pattern.append("b");
		FakeKey manyA = FakeKey.item("minecraft:stone", "minecraft:" + "a".repeat(60));
		long start = System.nanoTime();
		assertFalse(matches(pattern.toString(), manyA));
		long elapsedMs = (System.nanoTime() - start) / 1_000_000L;
		assertTrue(elapsedMs < 500, "wildcard matching took " + elapsedMs + " ms");
	}

	@Test
	void badTextsAreRefusedWithAPosition() {
		assertEquals(5, assertThrows(RuleSyntaxException.class, () -> TagExpression.parse("#c:a &")).position() - 1);
		assertThrows(RuleSyntaxException.class, () -> TagExpression.parse("(#c:a"));
		assertThrows(RuleSyntaxException.class, () -> TagExpression.parse("#c:a)"));
		assertThrows(RuleSyntaxException.class, () -> TagExpression.parse("()"));
		assertThrows(RuleSyntaxException.class, () -> TagExpression.parse("#c:a #c:b"));
		assertThrows(RuleSyntaxException.class, () -> TagExpression.parse("#C:Armors"));
		assertThrows(RuleSyntaxException.class, () -> TagExpression.parse("#a:b:c"));
		assertThrows(RuleSyntaxException.class, () -> TagExpression.parse("#:ingots"));
		assertThrows(RuleSyntaxException.class, () -> TagExpression.parse("#c:"));
		assertThrows(RuleSyntaxException.class, () -> TagExpression.parse(":"));
		assertThrows(RuleSyntaxException.class, () -> TagExpression.parse("!#c:"));
		assertThrows(RuleSyntaxException.class, () -> TagExpression.parse("#a/b:ingots"));
		assertThrows(RuleSyntaxException.class, () -> TagExpression.parse("# c:ingots"));
		assertThrows(RuleSyntaxException.class, () -> TagExpression.parse("& #c:ingots"));
		assertThrows(RuleSyntaxException.class, () -> TagExpression.parse("| #c:ingots"));
		assertThrows(RuleSyntaxException.class, () -> TagExpression.parse("#c:a & | #c:b"));
		assertThrows(RuleSyntaxException.class, () -> TagExpression.parse("#c:a & !"));
		assertThrows(RuleSyntaxException.class, () -> TagExpression.parse(""));
		assertThrows(RuleSyntaxException.class, () -> TagExpression.parse("   "));
		assertThrows(RuleSyntaxException.class, () -> TagExpression.parse("#a".repeat(200)));
	}

	@Test
	void twoDotsAreNoNamespace() {
		var refused = assertThrows(RuleSyntaxException.class, () -> TagExpression.parse("dirt | ..:stone"));
		assertEquals(7, refused.position());
	}

	@Test
	void namesItsTagsButNoWildcards() throws RuleSyntaxException {
		assertEquals(List.of("c:armors", "minecraft:dirt"),
				TagExpression.parse("#c:armors & !(dirt | #c:*/leather)").tags());
	}
}
