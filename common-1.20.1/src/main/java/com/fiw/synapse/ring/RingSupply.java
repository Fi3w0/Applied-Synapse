package com.fiw.synapse.ring;

import com.fiw.synapse.codec.KeyStacks;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

import com.fiw.synapse.AppliedSynapse;
import com.fiw.synapse.core.Saturated;
import com.fiw.synapse.grid.NetworkList;

import it.unimi.dsi.fastutil.objects.Object2LongMap;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.UseAnim;

import appeng.api.networking.IGrid;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.AEKey;

/**
 * What the network holds for the ring cards, read in one pass over the network's cached
 * list: the food Auto-feed may eat, arrows, plain rockets and totems.
 */
public record RingSupply(List<AEItemKey> foods, long food, long arrows, long rockets, long totems,
		List<AEItemKey> tippedKinds, List<AEItemKey> rocketKinds) {
	public static final TagKey<Item> FOOD_DENIED = TagKey.create(Registries.ITEM, AppliedSynapse.id("auto_feed_denied"));

	private record Counted(RingSupply supply, long listedAt) {
	}

	private static final Map<IGrid, Counted> WITH_TIPPED = new WeakHashMap<>();
	private static final Map<IGrid, Counted> WITHOUT_TIPPED = new WeakHashMap<>();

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
			if (key.getItem().isEdible() && isFood(KeyStacks.of(key))) {
				if (foods != null) {
					foods.add(key);
				}
				food = Saturated.add(food, amount);
			}
			if (key.getItem() == Items.ARROW || key.getItem() == Items.SPECTRAL_ARROW) {
				arrows = Saturated.add(arrows, amount);
			} else if (key.getItem() == Items.TIPPED_ARROW && tippedAllowed) {
				arrows = Saturated.add(arrows, amount);
				tippedKinds.add(key);
			} else if (isPlainRocket(key)) {
				rockets = Saturated.add(rockets, amount);
				rocketKinds.add(key);
			} else if (key.getItem() == Items.TOTEM_OF_UNDYING) {
				totems = Saturated.add(totems, amount);
			}
		}
		rocketKinds.sort(Comparator.comparingInt(RingSupply::flight).reversed());
		return new RingSupply(foods == null || foods.isEmpty() ? List.of() : List.copyOf(foods),
				food, arrows, rockets, totems, List.copyOf(tippedKinds), List.copyOf(rocketKinds));
	}

	/** Food the card may eat at all. Food points alone are not enough: without a way to eat it nobody can. */
	public static boolean isFood(ItemStack stack) {
		return stack.isEdible() && stack.getUseAnimation() != UseAnim.NONE && !stack.is(FOOD_DENIED);
	}

	private static int flight(AEItemKey rocket) {
		CompoundTag tag = rocket.getTag();
		if (tag != null && tag.contains("Fireworks", Tag.TAG_COMPOUND)) {
			CompoundTag fw = tag.getCompound("Fireworks");
			if (fw.contains("Flight", Tag.TAG_ANY_NUMERIC)) {
				return fw.getByte("Flight");
			}
		}
		return 1;
	}

	/** A rocket with no firework stars, which boosts an elytra without hurting the player. */
	public static boolean isPlainRocket(AEItemKey key) {
		if (key.getItem() != Items.FIREWORK_ROCKET) {
			return false;
		}
		CompoundTag tag = key.getTag();
		if (tag == null || !tag.contains("Fireworks", Tag.TAG_COMPOUND)) {
			return true;
		}
		return tag.getCompound("Fireworks").getList("Explosions", Tag.TAG_COMPOUND).isEmpty();
	}
}
