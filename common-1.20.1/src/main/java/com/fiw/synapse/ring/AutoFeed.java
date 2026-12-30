package com.fiw.synapse.ring;

import java.util.ArrayList;
import java.util.List;

import org.jetbrains.annotations.Nullable;

import com.fiw.synapse.codec.KeyStacks;
import com.fiw.synapse.core.ring.FoodPick;
import com.fiw.synapse.core.ring.RingSettings;
import com.fiw.synapse.ring.feed.FeedSettings;

import net.minecraft.world.entity.player.Player;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.ItemStack;

import appeng.api.stacks.AEItemKey;

/** Auto-feed card: eats food from the network when the player is hungry, as {@link FeedSettings} on the card say. */
public final class AutoFeed {
	private AutoFeed() {
	}

	/** Whether the player is hungry enough for the mode on the card. */
	public static boolean hungry(RingNetwork network, RingSettings settings) {
		Player player = network.player();
		int level = player.getFoodData().getFoodLevel();
		return level < FoodPick.FULL && !player.getAbilities().instabuild
				&& FoodPick.mayEat(onCard(network).mode(), level, settings.feedBelow());
	}

	private static FeedSettings onCard(RingNetwork network) {
		return FeedSettings.of(MeRingItem.cardStack(network.ring().stack(), RingCard.AUTO_FEED));
	}

	/** Eats one food. Returns whether something was eaten. */
	public static boolean feed(RingNetwork network, RingSupply supply, RingSettings settings) {
		Player player = network.player();
		AEItemKey key = take(network, supply.foods(), settings);
		if (key == null) {
			return false;
		}
		// The vanilla eating path: food, effects and what is left (a bowl, a bottle).
		ItemStack left = key.toStack(1).finishUsingItem(player.level(), player);
		Leftovers.store(network, left);
		network.fired();
		return true;
	}

	/** Takes the best food out of the network, or the next best when it lists one it cannot give. */
	@Nullable
	private static AEItemKey take(RingNetwork network, List<AEItemKey> foods, RingSettings settings) {
		Player player = network.player();
		FeedSettings card = onCard(network);
		List<AEItemKey> left = new ArrayList<>(foods);
		left.removeIf(key -> !card.allows(KeyStacks.of(key)));
		while (!left.isEmpty()) {
			int pick = FoodPick.choose(card.mode(), player.getFoodData().getFoodLevel(), player.isHurt(),
					settings.feedBelow(), left.stream().map(AutoFeed::gives).toList());
			if (pick < 0) {
				return null;
			}
			AEItemKey key = left.remove(pick);
			if (network.take(key, 1, settings.energyPerItem()) == 1) {
				return key;
			}
		}
		return null;
	}

	private static FoodPick.Food gives(AEItemKey key) {
		FoodProperties food = key.getItem().getFoodProperties();
		return food == null ? new FoodPick.Food(0, 0)
				: new FoodPick.Food(food.getNutrition(), food.getNutrition() * food.getSaturationModifier() * 2);
	}
}
