package com.fiw.synapse.core.ring;

import java.util.List;

/** Whether the Auto-feed card eats now, and which food. */
public final class FoodPick {
	/** A full food bar. */
	public static final int FULL = 20;
	/** From this food level on a player heals. */
	public static final int HEALS = 18;
	/** Down to this food level the smart mode waits for the food that lasts longest. */
	public static final int WAITS_DOWN_TO = 10;

	private FoodPick() {
	}

	/** What a food gives: food points and saturation points. */
	public record Food(int nutrition, float saturation) {
	}

	/** Whether the mode eats anything at this food level. Asked before the network's food is read. */
	public static boolean mayEat(FeedMode mode, int level, int below) {
		return level < FULL && (mode != FeedMode.AUTO || level <= below);
	}

	/**
	 * @param level the player's food level
	 * @param hurt whether the player has health to heal
	 * @param below the automatic mode eats at this food level or less
	 * @return the index of the food to eat, or -1 to eat nothing now
	 */
	public static int choose(FeedMode mode, int level, boolean hurt, int below, List<Food> foods) {
		if (!mayEat(mode, level, below)) {
			return -1;
		}
		int missing = FULL - level;
		return switch (mode) {
			case AUTO -> orSmallest(biggest(missing, foods), foods);
			case FULL -> {
				int fits = biggest(missing, foods);
				yield fits < 0 && level < HEALS ? smallest(foods) : fits;
			}
			case SMART -> {
				if (level <= WAITS_DOWN_TO || hurt && level < HEALS) {
					yield orSmallest(longest(missing, foods), foods);
				}
				// Bigger ones never fit before the waiting ends.
				int best = longest(FULL - WAITS_DOWN_TO, foods);
				yield best >= 0 && foods.get(best).nutrition() <= missing ? best : -1;
			}
		};
	}

	private static int orSmallest(int pick, List<Food> foods) {
		return pick >= 0 ? pick : smallest(foods);
	}

	/** The most food points that fit in {@code room}; of equal ones the one that lasts longer. */
	private static int biggest(int room, List<Food> foods) {
		int best = -1;
		for (int i = 0; i < foods.size(); i++) {
			Food food = foods.get(i);
			if (fits(food, room) && (best < 0 || food.nutrition() > foods.get(best).nutrition()
					|| food.nutrition() == foods.get(best).nutrition() && food.saturation() > foods.get(best).saturation())) {
				best = i;
			}
		}
		return best;
	}

	/** The most saturation that fits in {@code room}; of equal ones the bigger one. */
	private static int longest(int room, List<Food> foods) {
		int best = -1;
		for (int i = 0; i < foods.size(); i++) {
			Food food = foods.get(i);
			if (fits(food, room) && (best < 0 || food.saturation() > foods.get(best).saturation()
					|| food.saturation() == foods.get(best).saturation() && food.nutrition() > foods.get(best).nutrition())) {
				best = i;
			}
		}
		return best;
	}

	private static int smallest(List<Food> foods) {
		int best = -1;
		for (int i = 0; i < foods.size(); i++) {
			int nutrition = foods.get(i).nutrition();
			if (nutrition > 0 && (best < 0 || nutrition < foods.get(best).nutrition())) {
				best = i;
			}
		}
		return best;
	}

	private static boolean fits(Food food, int room) {
		return food.nutrition() > 0 && food.nutrition() <= room;
	}
}
