package com.fiw.synapse.ring;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

import com.fiw.synapse.AppliedSynapse;
import com.fiw.synapse.core.Saturated;
import com.fiw.synapse.grid.NetworkList;

import it.unimi.dsi.fastutil.objects.Object2LongMap;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.Fireworks;

import appeng.api.networking.IGrid;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.AEKey;

/**
 * What the network holds for the ring cards, read in one pass over the network's cached
 * list: the food Auto-feed may eat, arrows, plain rockets and totems.
 *
 * @param tippedKinds the tipped arrow kinds stored, when tipped arrows are allowed
 * @param rocketKinds the plain rocket kinds stored, those that fly longest first
 */
public record RingSupply(List<AEItemKey> foods, long food, long arrows, long rockets, long totems,
		List<AEItemKey> tippedKinds, List<AEItemKey> rocketKinds) {
	/** Food the Auto-feed card leaves alone. A datapack can change it. */
	public static final TagKey<Item> FOOD_DENIED = TagKey.create(Registries.ITEM, AppliedSynapse.id("auto_feed_denied"));

	/** What was counted from the list made at that time. */
	private record Counted(RingSupply supply, long listedAt) {
	}

	private static final Map<IGrid, Counted> WITH_TIPPED = new WeakHashMap<>();
	private static final Map<IGrid, Counted> WITHOUT_TIPPED = new WeakHashMap<>();

	/**
	 * The counts to show, without the foods. Everyone on the network gets the same ones until the shared
	 * list is made anew, so they are never older than {@code maxAge} ticks.
	 */
	static RingSupply shown(RingNetwork network, boolean tippedAllowed, int maxAge) {
		IGrid grid = network.grid();
		Map<IGrid, Counted> counts = tippedAllowed ? WITH_TIPPED : WITHOUT_TIPPED;
		NetworkList.of(grid, network.player().level().getGameTime(), maxAge);
		long listedAt = NetworkList.listedAt(grid);
		Counted counted = counts.get(grid);
		if (counted == null || counted.listedAt() != listedAt) {
			counted = new Counted(scan(network, tippedAllowed, false, maxAge), listedAt);
			counts.put(grid, counted);
		}
		return counted.supply();
	}

	public static RingSupply scan(RingNetwork network, boolean tippedAllowed) {
		return scan(network, tippedAllowed, true, 0);
	}

	/** @param maxAge how many ticks old the counts may be, see {@link NetworkList} */
	static RingSupply scan(RingNetwork network, boolean tippedAllowed, boolean collectFoods, int maxAge) {
		List<AEItemKey> foods = collectFoods ? new ArrayList<>() : null;
		long food = 0;
		long arrows = 0;
		long rockets = 0;
		long totems = 0;
		List<AEItemKey> tippedKinds = new ArrayList<>();
		List<AEItemKey> rocketKinds = new ArrayList<>();
		for (Object2LongMap.Entry<AEKey> entry : NetworkList.of(network.grid(), network.player().level().getGameTime(),
				maxAge)) {
			if (!(entry.getKey() instanceof AEItemKey key)) {
				continue;
			}
			long amount = Saturated.wrapped(entry.getLongValue());
			if (key.get(DataComponents.FOOD) != null && isFood(key.getReadOnlyStack())) {
				if (foods != null) {
					foods.add(key);
				}
				food = Saturated.add(food, amount);
			}
			if (key.is(Items.ARROW) || key.is(Items.SPECTRAL_ARROW)) {
				arrows = Saturated.add(arrows, amount);
			} else if (key.is(Items.TIPPED_ARROW) && tippedAllowed) {
				arrows = Saturated.add(arrows, amount);
				tippedKinds.add(key);
			} else if (isPlainRocket(key)) {
				rockets = Saturated.add(rockets, amount);
				rocketKinds.add(key);
			} else if (key.is(Items.TOTEM_OF_UNDYING)) {
				totems = Saturated.add(totems, amount);
			}
		}
		rocketKinds.sort(Comparator.comparingInt(RingSupply::flight).reversed());
		return new RingSupply(foods == null || foods.isEmpty() ? List.of() : List.copyOf(foods),
				food, arrows, rockets, totems, List.copyOf(tippedKinds), List.copyOf(rocketKinds));
	}

	/** Food the card may eat at all. Food points alone are not enough: without a way to eat it nobody can. */
	public static boolean isFood(ItemStack stack) {
		return stack.has(DataComponents.FOOD) && stack.getUseAnimation() != net.minecraft.world.item.UseAnim.NONE && !stack.is(FOOD_DENIED);
	}

	private static int flight(AEItemKey rocket) {
		Fireworks fireworks = rocket.get(DataComponents.FIREWORKS);
		return fireworks == null ? 1 : fireworks.flightDuration();
	}

	/** A rocket with no firework stars, which boosts an elytra without hurting the player. */
	public static boolean isPlainRocket(AEItemKey key) {
		if (!key.is(Items.FIREWORK_ROCKET)) {
			return false;
		}
		Fireworks fireworks = key.get(DataComponents.FIREWORKS);
		return fireworks == null || fireworks.explosions().isEmpty();
	}
}
