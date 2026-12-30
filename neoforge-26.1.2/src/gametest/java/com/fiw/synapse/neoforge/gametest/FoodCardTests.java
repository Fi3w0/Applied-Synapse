package com.fiw.synapse.neoforge.gametest;

import static com.fiw.synapse.neoforge.gametest.RingRig.BOOT_TICKS;
import static com.fiw.synapse.neoforge.gametest.RingRig.worn;
import static com.fiw.synapse.neoforge.gametest.StockKeeperTests.check;

import java.util.List;

import com.fiw.synapse.core.ring.FeedMode;
import com.fiw.synapse.ring.MeRingItem;
import com.fiw.synapse.ring.RingCard;
import com.fiw.synapse.ring.RingContent;
import com.fiw.synapse.ring.RingService;
import com.fiw.synapse.ring.feed.FeedMenu;
import com.fiw.synapse.ring.feed.FeedPayload;
import com.fiw.synapse.ring.feed.FeedPayload.Choice;
import com.fiw.synapse.ring.feed.FeedSettings;

import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.Rarity;

import appeng.api.stacks.AEItemKey;

/** What is set on an Auto-feed Card: the modes, the list, the protection, and the page that sets them. */
final class FoodCardTests {
	private static final int STORAGE_TICKS = 3;

	private FoodCardTests() {
	}

	/** Each mode at the food levels where it differs from the others. */
	static void modes(GameTestHelper helper) {
		RingRig rig = RingRig.build(helper);
		helper.startSequence().thenIdle(BOOT_TICKS).thenExecute(() -> {
			rig.insert(Items.COOKED_BEEF, 20);
			rig.insert(Items.BREAD, 20);
			rig.insert(Items.SWEET_BERRIES, 20);
		}).thenIdle(STORAGE_TICKS).thenExecute(() -> {
			Player player = rig.wearer(rig.ring(RingRig.card(RingCard.AUTO_FEED)));
			check(helper, settings(player).mode() == FeedMode.FULL, "a new card is not always full");
			eats(helper, player, 18, 20);
			eats(helper, player, 19, 19);
			eats(helper, player, 15, 20);
			set(player, settings(player).withMode(FeedMode.AUTO));
			eats(helper, player, 15, 15);
			eats(helper, player, 14, 19);
			set(player, settings(player).withMode(FeedMode.SMART));
			eats(helper, player, 13, 13);
			eats(helper, player, 12, 20);
			player.setHealth(10);
			eats(helper, player, 13, 18);
			eats(helper, player, 18, 18);
		}).thenSucceed();
	}

	/** Golden food, food with a coloured name and food with effects stay, until the player allows them. */
	static void protection(GameTestHelper helper) {
		RingRig rig = RingRig.build(helper);
		ItemStack rare = new ItemStack(Items.COOKED_CHICKEN);
		rare.set(DataComponents.RARITY, Rarity.RARE);
		List<AEItemKey> kept = List.of(AEItemKey.of(Items.GOLDEN_CARROT), AEItemKey.of(Items.CHICKEN), AEItemKey.of(rare));
		helper.startSequence().thenIdle(BOOT_TICKS).thenExecute(() -> kept.forEach(key -> rig.insert(key, 5)))
				.thenIdle(STORAGE_TICKS).thenExecute(() -> {
					Player player = rig.wearer(rig.ring(RingRig.card(RingCard.AUTO_FEED)));
					for (FeedMode mode : FeedMode.values()) {
						set(player, FeedSettings.DEFAULT.withMode(mode));
						eats(helper, player, 4, 4);
					}
					kept.forEach(key -> check(helper, rig.stored(key) == 5, "ate " + key));
					set(player, FeedSettings.DEFAULT.withProtect(false));
					eats(helper, player, 14, 20);
					// Golden apples stay whatever is set: they are in the tag a server decides about.
					rig.insert(Items.GOLDEN_APPLE, 1);
				}).thenIdle(STORAGE_TICKS).thenExecute(() -> {
					Player player = rig.wearer(rig.ring(RingRig.card(RingCard.AUTO_FEED)));
					set(player, FeedSettings.DEFAULT.withOnlyListed(true).withFood(0, Items.GOLDEN_APPLE));
					eats(helper, player, 4, 4);
				}).thenSucceed();
	}

	/** The list keeps foods away, or lets nothing else in, and then also names expensive food. */
	static void list(GameTestHelper helper) {
		RingRig rig = RingRig.build(helper);
		helper.startSequence().thenIdle(BOOT_TICKS).thenExecute(() -> {
			rig.insert(Items.BREAD, 5);
			rig.insert(Items.GOLDEN_CARROT, 5);
		}).thenIdle(STORAGE_TICKS).thenExecute(() -> {
			Player player = rig.wearer(rig.ring(RingRig.card(RingCard.AUTO_FEED)));
			set(player, FeedSettings.DEFAULT.withFood(3, Items.BREAD));
			eats(helper, player, 4, 4);
			set(player, FeedSettings.DEFAULT.withOnlyListed(true));
			eats(helper, player, 4, 4);
			set(player, FeedSettings.DEFAULT.withOnlyListed(true).withFood(0, Items.GOLDEN_CARROT));
			eats(helper, player, 4, 10);
			check(helper, rig.stored(Items.BREAD) == 5 && rig.stored(Items.GOLDEN_CARROT) == 4, "ate the wrong food");
		}).thenSucceed();
	}

	/** The page changes the card in the worn ring, takes no items, and ends with the ring. */
	static void pageInRing(GameTestHelper helper) {
		RingRig rig = RingRig.build(helper);
		helper.startSequence().thenIdle(BOOT_TICKS).thenExecute(() -> {
			ServerPlayer player = SecurityNetwork.player(helper, "synapse_eater");
			RingContent.slot.set(player, rig.ring(RingRig.card(RingCard.ARROW_SUPPLY), RingRig.card(RingCard.AUTO_FEED)));
			double power = RingRig.energy(worn(player));
			// A test player cannot open screens; the client scenario "food_page" goes through the ring screen.
			FeedMenu menu = FeedMenu.inRing(1, player.getInventory());
			player.containerMenu = menu;
			page(helper, player, menu);
			check(helper, settings(player).equals(expected()), "on the worn ring: " + settings(player));
			check(helper, MeRingItem.installed(worn(player), RingCard.ARROW_SUPPLY)
					&& RingRig.energy(worn(player)) == power, "the ring lost something");

			player.containerMenu = player.inventoryMenu;
			new FeedPayload(1, Choice.MODE_AUTO).apply(player);
			check(helper, settings(player).equals(expected()), "a closed page still changes the card");
			RingContent.slot.set(player, ItemStack.EMPTY);
			check(helper, !menu.stillValid(player), "a page without a ring");
		}).thenSucceed();
	}

	/** The same page for the card in the hand; put into a ring, it keeps what was set. */
	static void pageInHand(GameTestHelper helper) {
		ServerPlayer player = SecurityNetwork.player(helper, "synapse_eater");
		player.getInventory().setSelectedSlot(0);
		player.getInventory().setItem(0, new ItemStack(RingRig.card(RingCard.AUTO_FEED)));
		FeedMenu menu = new FeedMenu(1, player.getInventory());
		player.containerMenu = menu;
		page(helper, player, menu);
		ItemStack card = player.getInventory().getItem(0);
		check(helper, FeedSettings.of(card).equals(expected()), "on the card: " + FeedSettings.of(card));
		ItemStack ring = new ItemStack(RingContent.ring.get());
		check(helper, MeRingItem.cards(ring).addItems(card.copy()).isEmpty(), "the ring refused the card");
		RingContent.slot.set(player, ring);
		check(helper, settings(player).equals(expected()), "the ring forgot what was set");
		// Without the card the page is over.
		player.getInventory().setItem(0, ItemStack.EMPTY);
		check(helper, !menu.stillValid(player), "a page without a card");
		new FeedPayload(1, Choice.MODE_AUTO).apply(player);
		player.containerMenu = player.inventoryMenu;
		helper.succeed();
	}

	private static FeedSettings expected() {
		return FeedSettings.DEFAULT.withMode(FeedMode.SMART).withOnlyListed(true).withProtect(false)
				.withFood(0, Items.BREAD).withFood(5, Items.APPLE);
	}

	/** Every control once: buttons, a food clicked into a slot, one moved, one shift-clicked, and what is no food. */
	private static void page(GameTestHelper helper, ServerPlayer player, FeedMenu menu) {
		for (Choice choice : List.of(Choice.MODE_SMART, Choice.ONLY_LISTED, Choice.DO_NOT_PROTECT)) {
			new FeedPayload(menu.containerId, choice).apply(player);
		}
		menu.setFilter(2, new ItemStack(Items.APPLE, 7));
		menu.setFilter(5, new ItemStack(Items.APPLE, 7));
		menu.setFilter(6, new ItemStack(Items.STONE));
		menu.setFilter(7, new ItemStack(Items.CARROT));
		menu.setFilter(7, ItemStack.EMPTY);
		player.getInventory().setItem(9, new ItemStack(Items.BREAD, 3));
		player.getInventory().setItem(10, new ItemStack(Items.DIRT, 3));
		for (var slot : menu.slots) {
			if (slot.container == player.getInventory() && (slot.getContainerSlot() == 9 || slot.getContainerSlot() == 10)) {
				menu.quickMoveStack(player, slot.index);
			}
		}
		check(helper, player.getInventory().getItem(9).getCount() == 3, "the page took bread");
		check(helper, menu.getSlot(5).getItem().is(Items.APPLE) && menu.getSlot(2).getItem().isEmpty(), "the apple did not move");
	}

	private static void eats(GameTestHelper helper, Player player, int from, int to) {
		player.getFoodData().setFoodLevel(from);
		RingService.update(player);
		int level = player.getFoodData().getFoodLevel();
		check(helper, level == to, settings(player).mode() + " at " + from + " leads to " + level + ", not " + to);
	}

	private static FeedSettings settings(Player player) {
		return FeedSettings.of(card(MeRingItem.cards(worn(player))));
	}

	private static ItemStack card(Iterable<ItemStack> cards) {
		Item card = RingRig.card(RingCard.AUTO_FEED);
		for (ItemStack stack : cards) {
			if (stack.is(card)) {
				return stack;
			}
		}
		return ItemStack.EMPTY;
	}

	static void set(Player player, FeedSettings settings) {
		ItemStack ring = worn(player);
		var cards = MeRingItem.cards(ring);
		for (int slot = 0; slot < cards.size(); slot++) {
			ItemStack card = cards.getStackInSlot(slot).copy();
			if (card.is(RingRig.card(RingCard.AUTO_FEED))) {
				settings.save(card);
				cards.setItemDirect(slot, card);
			}
		}
		RingContent.slot.set(player, ring);
	}
}
