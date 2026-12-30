package com.fiw.synapse.ring;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

import com.fiw.synapse.core.ring.RingSettings;
import com.fiw.synapse.ring.feed.FeedMenu;
import com.fiw.synapse.ring.feed.FeedSettings;

import net.minecraft.core.component.DataComponentType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.component.ItemContainerContents;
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
	public static Supplier<DataComponentType<RingOptions>> options;
	public static Supplier<DataComponentType<List<Waypoint>>> waypoints;
	public static Supplier<DataComponentType<List<LoadoutSlot>>> loadout;
	/** The wireless terminal inside the ring. */
	public static Supplier<DataComponentType<ItemContainerContents>> terminal;
	/** On the Auto-feed Card: when it eats and what. */
	public static Supplier<DataComponentType<FeedSettings>> feedSettings;
	public static Supplier<MenuType<RingMenu>> menu;
	public static Supplier<MenuType<FeedMenu>> feedMenu;
	/** The same page for the card in the worn ring. */
	public static Supplier<MenuType<FeedMenu>> ringFeedMenu;
	public static Supplier<RingSettings> settings = () -> RingSettings.DEFAULT;
	/** The ring slot every player has. */
	public static RingSlot slot;
	/** Every place a ring can be worn: the ring slot first, then Curios when it is installed. */
	public static final List<WornItems> wornItems = new ArrayList<>();
	/** Tells players who can see the wearer that a card fired, so the ring's lines light up. */
	public static RingLook look;
	/** When the Totem backup card may work again. Saved with the player. */
	public static TotemReady totemReady;

	/** The ring slot, which the loader keeps on the player. */
	public interface RingSlot extends WornItems {
		ItemStack get(Player player);

		void set(Player player, ItemStack stack);
	}

	/** The ring's look on other players' screens. */
	public interface RingLook {
		boolean isWorn(Player player);

		void setWorn(Player player, boolean worn);

		void pulse(Player player);
	}

	/** The game time at which a player's Totem backup is ready. */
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
