package com.fiw.synapse.client.ring;

import com.fiw.synapse.client.compat.Tooltips;
import java.util.function.Consumer;

import org.jetbrains.annotations.Nullable;

import com.fiw.synapse.client.TextFit;
import com.fiw.synapse.client.ae.AePaint;
import com.fiw.synapse.client.look.HotSpot;
import com.fiw.synapse.client.look.Look;
import com.fiw.synapse.ring.MeRingItem;
import com.fiw.synapse.ring.RingActionPayload;
import com.fiw.synapse.ring.RingActionPayload.Action;
import com.fiw.synapse.ring.RingCard;
import com.fiw.synapse.ring.RingContent;
import com.fiw.synapse.ring.RingMenu;
import com.fiw.synapse.ring.RingOptions;
import com.fiw.synapse.ring.feed.FeedSettings;

import com.fiw.synapse.client.compat.GuiGraphics;
import com.fiw.synapse.client.compat.Tooltip;
import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * The four card bays: what each card does and whether it is on, next to its slot. Clicking the
 * label of a function card switches it; the Arrow Supply card also has the tipped arrow switch, and the
 * Auto-feed Card the way to its food page.
 */
final class CardBays {
	private static final String KEY = "gui.applied_synapse.ring.";
	private static final int WIDTH = 56;
	/** Clear of the board's print in the middle and of the tipped arrow switch. */
	private static final int STATE_WIDTH = 41;
	private static final int[] LABEL_X = { 54, 108, 54, 108 };
	private static final int[] LABEL_Y = { 29, 29, 85, 85 };
	/** The HUD slot is between the upper bays, with its switch on the right, the battery slot between the lower ones. */
	private static final int MIDDLE_LEFT = 97;
	private static final int[] MIDDLE_RIGHT = { 127, 115 };
	/** The eye: the HUD card's switch, painted dim on the board. */
	private static final int EYE_X = 119;
	private static final int EYE_Y = 28;
	private static final String[] EYE = { "..###..", ".#...#.", "#..#..#", ".#...#.", "..###.." };
	/** Side of the tipped arrow switch, at the end of the status line. */
	private static final int TIPPED = 11;

	private final RingMenu menu;
	private final HotSpot[] switches = new HotSpot[MeRingItem.CARD_SLOTS];
	private final HotSpot tipped;
	/** Opens the food page of the Auto-feed Card; it shows the food that stands for the mode. */
	private final HotSpot food;
	private final HotSpot eye;
	private final int left;
	private final int top;

	CardBays(RingMenu menu, int left, int top, Consumer<HotSpot> add) {
		this.menu = menu;
		this.left = left;
		this.top = top;
		// Before the switches: it lies on one of them and must get the click first.
		tipped = new HotSpot(left, top, TIPPED, TIPPED, Component.empty(),
				() -> RingKeys.send(RingActionPayload.of(Action.TOGGLE_TIPPED_ARROWS)), CardBays::paintTipped);
		add.accept(tipped);
		eye = new HotSpot(left + EYE_X - 1, top + EYE_Y - 2, 8, 9, Component.empty(),
				() -> toggle(MeRingItem.HUD_SLOT), CardBays::paintEye);
		add.accept(eye);
		food = new HotSpot(left, top, TIPPED, TIPPED, Component.empty(),
				() -> RingKeys.send(RingActionPayload.of(Action.FOOD_PAGE)), this::paintFood);
		add.accept(food);
		for (int i = 0; i < switches.length; i++) {
			int bay = i;
			switches[i] = new HotSpot(left + from(i), top + LABEL_Y[i] - 1, to(i) - from(i), 19, Component.empty(),
					() -> toggle(bay), (g, spot, lit) -> {
						if (lit) {
							spot.wash(g);
						}
					});
			add.accept(switches[i]);
		}
		update();
	}

	private ItemStack stack(int bay) {
		return menu.getSlot(1 + bay).getItem();
	}

	@Nullable
	private static RingCard cardIn(ItemStack stack) {
		for (RingCard card : RingCard.values()) {
			if (stack.is(RingContent.card(card))) {
				return card;
			}
		}
		return null;
	}

	private void toggle(int bay) {
		RingCard card = cardIn(stack(bay));
		if (card != null) {
			RingKeys.send(new RingActionPayload(Action.TOGGLE_CARD, card.ordinal(), ""));
		}
	}

	/** Matches the switches to the cards in the slots, once a tick. */
	void update() {
		RingOptions options = RingView.status().options();
		tipped.visible = false;
		food.visible = false;
		eye.visible = cardIn(stack(MeRingItem.HUD_SLOT)) != null;
		if (eye.visible) {
			name(eye, stack(MeRingItem.HUD_SLOT), options.enabled(RingCard.HUD));
		}
		for (int i = 0; i < switches.length; i++) {
			ItemStack stack = stack(i);
			RingCard card = cardIn(stack);
			switches[i].visible = card != null;
			if (card == null) {
				continue;
			}
			name(switches[i], stack, options.enabled(card));
			int from = from(i, card);
			switches[i].x = left + from;
			switches[i].setWidth(to(i) - from);
			if (card == RingCard.ARROW_SUPPLY) {
				place(tipped, i, Component.translatable(KEY + (options.tippedArrows() ? "tipped_on" : "tipped_off")));
			} else if (card == RingCard.AUTO_FEED) {
				place(food, i, Component.translatable(KEY + "food_page", FeedScreen.name(FeedSettings.of(stack).mode())));
			}
		}
	}

	/** Puts a card's own small switch beside its state. */
	private void place(HotSpot spot, int bay, Component tip) {
		spot.visible = true;
		spot.x = left + tippedX(bay);
		spot.y = top + LABEL_Y[bay] + 8;
		if (!tip.equals(spot.getMessage())) {
			spot.setMessage(tip);
			Tooltips.set(spot, Tooltip.create(tip));
		}
	}

	private static boolean hasSmallSwitch(@Nullable RingCard card) {
		return card == RingCard.ARROW_SUPPLY || card == RingCard.AUTO_FEED;
	}

	private static void name(HotSpot spot, ItemStack card, boolean on) {
		Component tip = Component.translatable(KEY + (on ? "switch_off" : "switch_on"), card.getHoverName());
		if (!tip.equals(spot.getMessage())) {
			spot.setMessage(tip);
			Tooltips.set(spot, Tooltip.create(tip));
		}
	}

	private static void paintEye(GuiGraphics g, HotSpot spot, boolean lit) {
		if (lit) {
			spot.wash(g);
		}
		int color = RingView.status().options().enabled(RingCard.HUD) ? Look.GREEN : Look.RED;
		for (int y = 0; y < EYE.length; y++) {
			for (int x = 0; x < EYE[y].length(); x++) {
				if (EYE[y].charAt(x) == '#') {
					g.fill(spot.x + 1 + x, spot.y + 2 + y, spot.x + 2 + x, spot.y + 3 + y, color);
				}
			}
		}
	}

	/** Which bays send power to the ring: energy cards, and function cards that are on. */
	boolean[] lit() {
		boolean[] lit = new boolean[switches.length];
		for (int i = 0; i < lit.length; i++) {
			RingCard card = cardIn(stack(i));
			lit[i] = RingView.status().worn() && !stack(i).isEmpty()
					&& (card == null || RingView.status().options().enabled(card));
		}
		return lit;
	}

	/** Draws the names and states, relative to the screen's corner. */
	void labels(GuiGraphics g, Font font) {
		for (int i = 0; i < switches.length; i++) {
			ItemStack stack = stack(i);
			RingCard card = cardIn(stack);
			TextFit.Align align = rightSide(i) ? TextFit.Align.RIGHT : TextFit.Align.LEFT;
			int x = from(i, card);
			int room = to(i) - x;
			int y = LABEL_Y[i];
			if (stack.isEmpty()) {
				TextFit.box(g, font, Component.translatable(KEY + "bay_free"), x, y, room, 8, Look.CYAN_DIM, align);
				TextFit.box(g, font, Component.translatable(KEY + "bay_empty"), x, y + 9, room, 8, Look.CYAN_DIM, align);
				continue;
			}
			Component name = Component.translatable(KEY + "card." + (card == null ? "energy" : card.id()));
			Look.glow(g, font, name, x, y, room, 8, Look.CYAN, Look.CYAN_GLOW, align);
			boolean on = card != null && RingView.status().options().enabled(card);
			Component state = Component.translatable(KEY + (card == null ? "battery" : on ? "on" : "off"));
			int width = Math.min(room, hasSmallSwitch(card) ? STATE_WIDTH - TIPPED - 1 : STATE_WIDTH);
			TextFit.box(g, font, state, rightSide(i) ? x + room - width : x, y + 9, width, 8,
					card == null ? Look.MAGENTA : on ? Look.GREEN : Look.RED, align);
		}
	}

	/** Where a bay's text and switch begin and end. They stop at the slot in the middle. */
	private static int from(int bay) {
		return rightSide(bay) ? MIDDLE_RIGHT[bay / 2] : LABEL_X[bay];
	}

	/** In the upper right bay the tipped arrow switch takes the room beside the eye, and the rest starts after it. */
	private static int from(int bay, @Nullable RingCard card) {
		return bay == 1 && hasSmallSwitch(card) ? tippedX(bay) + TIPPED : from(bay);
	}

	private static int to(int bay) {
		return rightSide(bay) ? LABEL_X[bay] + WIDTH : MIDDLE_LEFT;
	}

	/** The tipped arrow switch, beside the state and clear of the slot in the middle. */
	private static int tippedX(int bay) {
		int fromMiddle = WIDTH - STATE_WIDTH;
		return rightSide(bay) ? LABEL_X[bay] + fromMiddle : LABEL_X[bay + 1] - TIPPED - fromMiddle + 2;
	}

	private static boolean rightSide(int bay) {
		return bay % 2 == 1;
	}

	/** A small tipped arrow, dimmed while tipped arrows stay in the network. */
	private static void paintTipped(GuiGraphics g, HotSpot spot, boolean lit) {
		boolean on = RingView.status().options().tippedArrows();
		paintSmall(g, spot, lit, on, new ItemStack(Items.TIPPED_ARROW));
	}

	private void paintFood(GuiGraphics g, HotSpot spot, boolean lit) {
		for (int i = 0; i < switches.length; i++) {
			if (cardIn(stack(i)) == RingCard.AUTO_FEED) {
				paintSmall(g, spot, lit, RingView.status().options().enabled(RingCard.AUTO_FEED),
						FeedScreen.icon(FeedSettings.of(stack(i)).mode()));
			}
		}
	}

	private static void paintSmall(GuiGraphics g, HotSpot spot, boolean lit, boolean on, ItemStack icon) {
		int x = spot.x;
		int y = spot.y;
		g.fill(x, y, x + TIPPED, y + TIPPED, lit ? Look.CYAN : on ? Look.GREEN : Look.CYAN_OFF);
		g.fill(x + 1, y + 1, x + TIPPED - 1, y + TIPPED - 1, Look.OUTLINE);
		var pose = g.pose();
		pose.pushPose();
		pose.translate(x + 1, y + 1, 0);
		pose.scale(9 / 16.0F, 9 / 16.0F, 1);
		g.renderFakeItem(icon, 0, 0);
		pose.popPose();
		if (!on) {
			AePaint.veil(g, x + 1, y + 1, TIPPED - 2, TIPPED - 2, RingPalette.DIM);
		}
	}
}
