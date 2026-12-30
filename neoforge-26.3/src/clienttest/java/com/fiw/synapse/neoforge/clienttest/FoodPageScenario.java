package com.fiw.synapse.neoforge.clienttest;

import com.fiw.synapse.client.ring.FeedScreen;
import com.fiw.synapse.client.ring.RingScreen;
import com.fiw.synapse.core.ring.FeedMode;
import com.fiw.synapse.ring.MeRingItem;
import com.fiw.synapse.ring.RingCard;
import com.fiw.synapse.ring.RingContent;
import com.fiw.synapse.ring.feed.FeedSettings;

import com.mojang.blaze3d.platform.InputConstants;

import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import appeng.client.gui.widgets.TabButton;

/**
 * The food page of the Auto-feed Card: from the ring screen and back, and from the card in the hand. Mode, list
 * and protection reach the card, and what is listed shows.
 */
final class FoodPageScenario implements ClientScenario {
	@Override
	public String name() {
		return "food_page";
	}

	@Override
	public void run(TestClient test) {
		test.onServer(server -> {
			ServerPlayer player = player(server);
			ItemStack ring = new ItemStack(RingContent.ring.get());
			MeRingItem.cards(ring).addItems(new ItemStack(RingContent.card(RingCard.AUTO_FEED)));
			MeRingItem.cards(ring).addItems(new ItemStack(RingContent.card(RingCard.ARROW_SUPPLY)));
			RingContent.slot.set(player, ring);
			player.getInventory().clearContent();
			player.getInventory().setItem(0, new ItemStack(RingContent.card(RingCard.AUTO_FEED)));
			player.getInventory().setItem(9, new ItemStack(Items.COOKED_BEEF, 12));
			player.getInventory().setItem(10, new ItemStack(Items.GOLDEN_CARROT, 3));
			player.getInventory().setItem(11, new ItemStack(Items.HONEY_BOTTLE, 2));
		});
		test.input.key(InputConstants.KEY_N);
		test.waitClient("the ring screen", () -> test.minecraft.gui.screen() instanceof RingScreen);
		test.waitTicks(20);
		int[] food = widget(test, 2);
		test.input.move(food[0], food[1]);
		test.waitTicks(3);
		test.screenshot("ring");
		test.input.clickAt(food[0], food[1]);
		open(test);
		shoot(test, "new_card");

		click(test, "gui.applied_synapse.auto_feed.mode.smart");
		test.waitServer("smart saturation", server -> inRing(server).mode() == FeedMode.SMART);
		// The three foods of the inventory; the injected mouse cannot hold shift, so this is what a shift-click sends.
		test.client(() -> {
			var menu = ((FeedScreen) test.minecraft.gui.screen()).getMenu();
			for (var slot : menu.slots) {
				if (slot.container == test.minecraft.player.getInventory() && slot.getContainerSlot() >= 9
						&& slot.getContainerSlot() <= 11) {
					test.minecraft.gameMode.handleContainerInput(menu.containerId, slot.index, 0,
							net.minecraft.world.inventory.ContainerInput.QUICK_MOVE, test.minecraft.player);
				}
			}
		});
		test.waitServer("three foods listed", server -> inRing(server).list().size() == 3);
		test.waitTicks(5);
		shoot(test, "listed");
		// A click with an empty hand takes a food off the list.
		int[] slot = test.client(() -> {
			var screen = (FeedScreen) test.minecraft.gui.screen();
			var first = screen.getMenu().getSlot(0);
			return new int[] { screen.getLeftPos() + first.x + 8, screen.getTopPos() + first.y + 8 };
		});
		test.input.clickAt(slot[0], slot[1]);
		test.waitServer("two foods listed", server -> inRing(server).list().size() == 2);
		click(test, "gui.applied_synapse.auto_feed.never_listed");
		test.waitServer("only the listed foods", server -> inRing(server).onlyListed());
		test.waitTicks(5);
		shoot(test, "only_listed");

		int[] tab = test.client(() -> test.minecraft.gui.screen().children().stream().filter(TabButton.class::isInstance)
				.map(AbstractWidget.class::cast).map(back -> new int[] { back.getX() + 10, back.getY() + 10 })
				.findFirst().orElseThrow(() -> new AssertionError("no way back to the ring")));
		test.input.clickAt(tab[0], tab[1]);
		test.waitClient("the ring screen again", () -> test.minecraft.gui.screen() instanceof RingScreen);
		test.input.key(InputConstants.KEY_ESCAPE);
		test.waitClient("no screen", () -> test.minecraft.gui.screen() == null);

		test.client(() -> {
			test.minecraft.player.getInventory().setSelectedSlot(0);
			test.minecraft.gameMode.useItem(test.minecraft.player, net.minecraft.world.InteractionHand.MAIN_HAND);
		});
		open(test);
		click(test, "gui.applied_synapse.auto_feed.protect_on");
		test.waitServer("the held card without protection",
				server -> !FeedSettings.of(player(server).getInventory().getItem(0)).protect());
		test.check(test.server(server -> inRing(server).protect()), "the held card changed the one in the ring");
		test.waitTicks(5);
		shoot(test, "held");
		test.input.key(InputConstants.KEY_ESCAPE);
		test.waitClient("the page closed", () -> test.minecraft.gui.screen() == null);
	}

	private static void open(TestClient test) {
		test.waitClient("the food page", () -> test.minecraft.gui.screen() instanceof FeedScreen);
		test.waitTicks(5);
	}

	private static void shoot(TestClient test, String name) {
		test.input.move(1, 1);
		test.waitTicks(2);
		test.screenshot(name);
		ScreenChecks.insideWindow(test);
	}

	private static void click(TestClient test, String label) {
		int[] at = test.client(() -> {
			String text = net.minecraft.client.resources.language.I18n.get(label);
			return test.minecraft.gui.screen().children().stream().filter(AbstractWidget.class::isInstance)
					.map(AbstractWidget.class::cast).filter(widget -> widget.getMessage().getString().equals(text))
					.map(widget -> new int[] { widget.getX() + 5, widget.getY() + 5 })
					.findFirst().orElseThrow(() -> new AssertionError("no button " + text));
		});
		test.input.clickAt(at[0], at[1]);
	}

	/** The ring screen's button with this index: tipped arrows, the eye, the food page. */
	private static int[] widget(TestClient test, int index) {
		return test.client(() -> {
			var button = test.minecraft.gui.screen().children().stream()
					.filter(com.fiw.synapse.client.look.HotSpot.class::isInstance)
					.map(AbstractWidget.class::cast).skip(index).findFirst().orElseThrow();
			return new int[] { button.getX() + 5, button.getY() + 5 };
		});
	}

	private static FeedSettings inRing(MinecraftServer server) {
		return FeedSettings.of(MeRingItem.cards(RingContent.slot.get(player(server))).getStackInSlot(0));
	}

	private static ServerPlayer player(MinecraftServer server) {
		return server.getPlayerList().getPlayers().getFirst();
	}
}
