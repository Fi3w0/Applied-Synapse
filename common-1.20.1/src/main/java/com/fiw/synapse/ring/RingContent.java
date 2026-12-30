package com.fiw.synapse.ring;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

import com.fiw.synapse.ItemTagData;
import com.fiw.synapse.codec.LenientCodecs;
import com.fiw.synapse.core.ring.RingSettings;
import com.fiw.synapse.ring.feed.FeedMenu;
import com.fiw.synapse.ring.feed.FeedSettings;

import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/** Registered objects and hooks of the ME Ring. The loader module fills these in. */
public final class RingContent {
	public static Supplier<Item> ring;
	public static final Map<RingCard, Supplier<Item>> cards = new EnumMap<>(RingCard.class);
	public static Supplier<Item> denseEnergyCard;
	public static Supplier<Item> singularityEnergyCard;
	public static Supplier<Item> creativeEnergyCard;
	/** Takes the ring to its network from any distance and dimension. */
	public static Supplier<Item> signalCard;
	public static final ItemTagData<RingOptions> options = ItemTagData.lenient("ring_options", RingOptions.CODEC,
			RingOptions.DEFAULT);
	public static final ItemTagData<List<Waypoint>> waypoints = ItemTagData.lenient("ring_waypoints",
			LenientCodecs.list(Waypoint.CODEC, Waypoint.MAX), List.of());
	public static final ItemTagData<List<LoadoutSlot>> loadout = ItemTagData.lenient("ring_loadout",
			LenientCodecs.list(LoadoutSlot.CODEC, LoadoutSlot.MAX), List.of());
	/** On the Auto-feed Card: when it eats and what. */
	public static final ItemTagData<FeedSettings> feedSettings = ItemTagData.lenient("auto_feed", FeedSettings.CODEC,
			FeedSettings.DEFAULT);
	public static Supplier<MenuType<RingMenu>> menu;
	public static Supplier<MenuType<FeedMenu>> feedMenu;
	/** The same page for the card in the worn ring. */
	public static Supplier<MenuType<FeedMenu>> ringFeedMenu;
	public static Supplier<RingSettings> settings = () -> RingSettings.DEFAULT;
	public static RingSlot slot;
	public static final List<WornItems> wornItems = new ArrayList<>();
	public static RingLook look;
	public static TotemReady totemReady;

	public interface RingSlot extends WornItems {
		ItemStack get(Player player);

		void set(Player player, ItemStack stack);
	}

	public interface RingLook {
		RingLookData of(Player player);

		boolean isWorn(Player player);

		void setWorn(Player player, boolean worn);

		void pulse(Player player);
	}

	public interface TotemReady {
		long get(Player player);

		void set(Player player, long gameTime);
	}

	public static Item card(RingCard card) {
		return cards.get(card).get();
	}

	private RingContent() {
	}
}
