package com.fiw.synapse.core.ring;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import com.fiw.synapse.core.ring.FoodPick.Food;

import org.junit.jupiter.api.Test;

class FoodPickTest {
	private static final Food STEAK = new Food(8, 12.8F);
	private static final Food BREAD = new Food(5, 6);
	private static final Food POTATO = new Food(5, 7);
	private static final Food BERRIES = new Food(2, 0.4F);
	private static final Food NOTHING = new Food(0, 0);
	private static final int BELOW = 14;

	private static int pick(FeedMode mode, int level, boolean hurt, Food... foods) {
		return FoodPick.choose(mode, level, hurt, BELOW, List.of(foods));
	}

	@Test
	void autoWaitsForTheLimitAndWastesNothing() {
		assertEquals(-1, pick(FeedMode.AUTO, 15, true, BREAD));
		assertEquals(1, pick(FeedMode.AUTO, 14, false, STEAK, BREAD, BERRIES));
		assertEquals(0, pick(FeedMode.AUTO, 12, false, STEAK, BREAD, BERRIES));
		// Of two that are as big, the one that lasts longer.
		assertEquals(1, pick(FeedMode.AUTO, 14, false, BREAD, POTATO));
		// Nothing fits: the smallest.
		assertEquals(0, pick(FeedMode.AUTO, 14, false, STEAK));
		assertEquals(-1, pick(FeedMode.AUTO, 2, false));
		assertEquals(-1, pick(FeedMode.AUTO, 2, false, NOTHING));
	}

	@Test
	void fullEatsWhatFitsAndKeepsThePlayerHealing() {
		assertEquals(-1, pick(FeedMode.FULL, 20, true, BERRIES));
		assertEquals(-1, pick(FeedMode.FULL, 19, false, STEAK, BERRIES));
		assertEquals(1, pick(FeedMode.FULL, 18, false, STEAK, BERRIES));
		assertEquals(-1, pick(FeedMode.FULL, 18, true, STEAK));
		// Below 18 nobody heals, so a food that is too big goes too.
		assertEquals(0, pick(FeedMode.FULL, 17, false, STEAK));
	}

	@Test
	void smartWaitsForTheFoodThatLasts() {
		assertEquals(-1, pick(FeedMode.SMART, 13, false, STEAK, BREAD));
		assertEquals(0, pick(FeedMode.SMART, 12, false, STEAK, BREAD));
		assertEquals(1, pick(FeedMode.SMART, 15, false, BREAD, POTATO));
		// Hurt and not healing: the best that fits now, and if none does, the smallest.
		assertEquals(1, pick(FeedMode.SMART, 13, true, STEAK, BREAD));
		assertEquals(1, pick(FeedMode.SMART, 17, true, STEAK, BREAD));
		assertEquals(-1, pick(FeedMode.SMART, 18, true, STEAK, BREAD));
		// A feast that never fits does not keep the player hungry.
		assertEquals(0, pick(FeedMode.SMART, 12, false, STEAK, new Food(14, 20)));
		assertEquals(0, pick(FeedMode.SMART, 10, false, new Food(14, 20)));
	}

	@Test
	void namesAreRead() {
		assertEquals(FeedMode.SMART, FeedMode.byId("smart", FeedMode.FULL));
		assertEquals(FeedMode.FULL, FeedMode.byId("later", FeedMode.FULL));
		assertTrue(FoodPick.mayEat(FeedMode.SMART, 19, BELOW));
		assertFalse(FoodPick.mayEat(FeedMode.AUTO, 19, BELOW));
	}
}
