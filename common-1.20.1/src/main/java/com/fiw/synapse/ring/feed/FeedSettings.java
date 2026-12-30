package com.fiw.synapse.ring.feed;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import com.fiw.synapse.codec.BufCodec;
import com.fiw.synapse.codec.BufCodecs;
import com.fiw.synapse.codec.EnumCodecs;
import com.fiw.synapse.codec.LenientCodecs;
import com.fiw.synapse.core.ring.FeedMode;
import com.fiw.synapse.ring.RingContent;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * What a player set on an Auto-feed Card.
 *
 * @param onlyListed whether the list holds the only foods to eat, or the ones never to eat
 * @param protect leaves expensive food alone, see {@link ExpensiveFood}
 */
public record FeedSettings(FeedMode mode, boolean onlyListed, boolean protect, List<Listed> list) {
	public static final int SLOTS = 18;
	public static final FeedSettings DEFAULT = new FeedSettings(FeedMode.FULL, false, true, List.of());

	/** One food of the list and the slot it is shown in. The kind of item counts, not its data. */
	public record Listed(int slot, Item food) {
		private static final Codec<Listed> CODEC = RecordCodecBuilder.create(instance -> instance.group(
				Codec.intRange(0, SLOTS - 1).fieldOf("slot").forGetter(Listed::slot),
				BuiltInRegistries.ITEM.byNameCodec().fieldOf("food").forGetter(Listed::food))
				.apply(instance, Listed::new));
		private static final BufCodec<FriendlyByteBuf, Listed> STREAM_CODEC = BufCodec.composite(
				BufCodecs.VAR_INT, Listed::slot,
				BufCodecs.registry(BuiltInRegistries.ITEM), Listed::food,
				Listed::new);
	}

	public static final Codec<FeedSettings> CODEC = RecordCodecBuilder.create(instance -> instance.group(
			Codec.STRING.xmap(id -> FeedMode.byId(id, DEFAULT.mode), FeedMode::id)
					.optionalFieldOf("mode", DEFAULT.mode).forGetter(FeedSettings::mode),
			Codec.BOOL.optionalFieldOf("only_listed", DEFAULT.onlyListed).forGetter(FeedSettings::onlyListed),
			Codec.BOOL.optionalFieldOf("protect", DEFAULT.protect).forGetter(FeedSettings::protect),
			LenientCodecs.list(Listed.CODEC, SLOTS).optionalFieldOf("list", List.of()).forGetter(FeedSettings::list))
			.apply(instance, FeedSettings::new));
	public static final BufCodec<FriendlyByteBuf, FeedSettings> STREAM_CODEC = BufCodec.composite(
			EnumCodecs.of(FeedMode.class), FeedSettings::mode,
			BufCodecs.BOOL, FeedSettings::onlyListed,
			BufCodecs.BOOL, FeedSettings::protect,
			Listed.STREAM_CODEC.apply(BufCodecs.list(SLOTS)), FeedSettings::list,
			FeedSettings::new);

	public static FeedSettings of(ItemStack card) {
		return RingContent.feedSettings.getOrDefault(card, DEFAULT);
	}

	public void save(ItemStack card) {
		RingContent.feedSettings.set(card, this);
	}

	/** Whether the player lets the card eat this. */
	public boolean allows(ItemStack food) {
		if (onlyListed) {
			// Named by the player, so expensive or not.
			return lists(food.getItem());
		}
		return !lists(food.getItem()) && !(protect && ExpensiveFood.is(food));
	}

	public boolean lists(Item food) {
		return list.stream().anyMatch(listed -> listed.food() == food);
	}

	/** The food shown in a slot, or air. */
	public Item food(int slot) {
		return list.stream().filter(listed -> listed.slot() == slot).map(Listed::food).findFirst().orElse(Items.AIR);
	}

	/** Puts a food into a slot; air empties it. A food that is already listed moves there. */
	public FeedSettings withFood(int slot, Item food) {
		List<Listed> next = new ArrayList<>(list);
		next.removeIf(listed -> listed.slot() == slot || listed.food() == food);
		if (food != Items.AIR && slot >= 0 && slot < SLOTS) {
			next.add(new Listed(slot, food));
		}
		// Cards set the same way stack, whatever came first.
		next.sort(Comparator.comparingInt(Listed::slot));
		return new FeedSettings(mode, onlyListed, protect, List.copyOf(next));
	}

	public FeedSettings withMode(FeedMode next) {
		return new FeedSettings(next, onlyListed, protect, list);
	}

	public FeedSettings withOnlyListed(boolean next) {
		return new FeedSettings(mode, next, protect, list);
	}

	public FeedSettings withProtect(boolean next) {
		return new FeedSettings(mode, onlyListed, next, list);
	}
}
