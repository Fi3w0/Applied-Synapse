package com.fiw.synapse.client.hud;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import org.jetbrains.annotations.Nullable;

import com.fiw.synapse.client.hud.draw.HudCanvas;
import com.fiw.synapse.client.hud.draw.HudIcon;
import com.fiw.synapse.core.CountFormat;
import com.fiw.synapse.ring.RingCard;
import com.fiw.synapse.ring.RingStatusPayload;

import net.minecraft.util.Util;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** The network's food, arrows, rockets and totems, for the supply cards in the ring, and which just went down. */
final class Supplies {
	/** How long a count that went down stays marked, in milliseconds. */
	private static final long MARKED = 2500;
	private static final long[] DROPPED = new long[Kind.values().length];
	@Nullable
	private static RingStatusPayload.NetworkView last;

	enum Kind {
		FOOD(RingCard.AUTO_FEED, HudIcon.FOOD),
		ARROWS(RingCard.ARROW_SUPPLY, HudIcon.ARROW),
		ROCKETS(RingCard.ROCKET_SUPPLY, HudIcon.ROCKET),
		/** The game's own item is its icon. */
		TOTEMS(RingCard.TOTEM_BACKUP, null);

		private final RingCard card;
		@Nullable
		private final HudIcon icon;

		Kind(RingCard card, @Nullable HudIcon icon) {
			this.card = card;
			this.icon = icon;
		}

		private long count(RingStatusPayload.NetworkView network) {
			return switch (this) {
				case FOOD -> network.food();
				case ARROWS -> network.arrows();
				case ROCKETS -> network.rockets();
				case TOTEMS -> network.totems();
			};
		}
	}

	record Supply(Kind kind, long count) {
		/** Went down a moment ago. */
		boolean dropped() {
			return Util.getMillis() - DROPPED[kind.ordinal()] < MARKED;
		}

		/** Icon and count from the middle of the icon. */
		void draw(HudCanvas canvas, float x, float y, float size, int calm) {
			int color = dropped() ? HudPalette.WARN : count == 0 ? HudPalette.ROSE : calm;
			if (kind.icon == null) {
				canvas.item(new ItemStack(Items.TOTEM_OF_UNDYING), x, y);
			} else {
				canvas.icon(kind.icon, x, y);
			}
			canvas.left(CountFormat.compact(count), x + (size < 1 ? 7 : 7.6F), y - 3.4F * size, size, color);
		}
	}

	private Supplies() {
	}

	/** Resets retained supply counters on world exit. */
	static void clear() {
		Arrays.fill(DROPPED, 0L);
		last = null;
	}

	/** Those whose card works, in a fixed order; empty without the ME HUD card. */
	static List<Supply> of(RingStatusPayload status) {
		var network = status.network();
		if (network == null) {
			last = null;
			return List.of();
		}
		List<Supply> supplies = new ArrayList<>();
		for (Kind kind : Kind.values()) {
			if (last != null && last != network && kind.count(network) < kind.count(last)) {
				DROPPED[kind.ordinal()] = Util.getMillis();
			}
			if (status.active(kind.card)) {
				supplies.add(new Supply(kind, kind.count(network)));
			}
		}
		last = network;
		return supplies;
	}
}
