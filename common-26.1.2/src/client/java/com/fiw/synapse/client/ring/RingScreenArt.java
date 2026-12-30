package com.fiw.synapse.client.ring;

import com.fiw.synapse.client.look.Look;
import com.fiw.synapse.client.look.ScreenArt;
import com.fiw.synapse.client.look.ScreenArt.Band;
import com.fiw.synapse.client.look.ScreenArt.Sprite;
import com.fiw.synapse.ring.RingMenu;
import com.fiw.synapse.ring.RingStatus;
import com.fiw.synapse.ring.RingStatusPayload;

import net.minecraft.client.gui.GuiGraphicsExtractor;

/** The ring screen's picture and everything that moves on it. */
final class RingScreenArt {
	private static final ScreenArt ART = new ScreenArt("me_ring", 336, 232, 1008, 412);
	private static final Sprite RING_GHOST = Sprite.still(98, 58, 16, 16, 0, 0);
	/** The lit trace from each card bay to the ring, in slot order. */
	private static final Sprite[] TRACES = {
			new Sprite(38, 48, 58, 14, 17, 0, 16, 2),
			new Sprite(118, 48, 63, 14, 0, 17, 16, 2),
			new Sprite(38, 72, 58, 11, 0, 32, 16, 2),
			new Sprite(118, 72, 63, 11, 0, 44, 16, 2) };
	private static final Sprite SOCKET = new Sprite(93, 53, 26, 26, 0, 56, 8, 3);
	private static final Sprite TITLE_LED = Sprite.still(102, 9, 3, 3, 209, 56);
	private static final Sprite LOCK_LED = Sprite.still(315, 205, 5, 5, 550, 56);
	private static final Band[] BANDS = {
			new Band(Sprite.still(212, 22, 100, 6, 219, 56), 34),
			new Band(Sprite.still(212, 62, 100, 6, 320, 56), 46),
			new Band(Sprite.still(186, 122, 128, 6, 421, 56), 50) };
	private static final Sprite[] BOOT = {
			new Sprite(212, 22, 100, 34, 556, 56, 2, 4),
			new Sprite(212, 62, 100, 46, 757, 56, 2, 4),
			new Sprite(186, 122, 128, 50, 0, 103, 2, 4),
			new Sprite(22, 22, 176, 90, 257, 103, 2, 4) };
	private static final Sprite BOOT_TEAR = new Sprite(199, 34, 107, 162, 610, 103, 3, 1);
	private static final Sprite TEAR = new Sprite(197, 57, 118, 145, 0, 266, 2, 1);
	private static final int TEAR_EVERY = 240;
	private static final int SEGMENTS = 16;
	private static final int SEGMENT_X = 217;
	private static final int SEGMENT_Y = 78;

	private RingScreenArt() {
	}

	/**
	 * The picture with its lamps.
	 *
	 * @param lit which card bays send power to the ring
	 * @param ringShown the ring slot holds a ring, so no ghost is drawn in it
	 */
	static void background(GuiGraphicsExtractor g, int left, int top, int tick, RingStatusPayload status,
			boolean[] lit, boolean ringShown) {
		ART.base(g, left, top);
		if (!ringShown) {
			// Faint when nothing is worn, full when the ring is worn in a Curios slot.
			ART.draw(g, left, top, RING_GHOST, tick, status.worn() ? 255 : 90);
		}
		boolean online = status.worn() && status.status() == RingStatus.ONLINE;
		for (int bay = 0; bay < TRACES.length; bay++) {
			if (lit[bay]) {
				ART.draw(g, left, top, TRACES[bay], tick);
			}
		}
		// The terminal and the Signal Card sit where the picture has two chips, in the frame of a card bay.
		bay(g, left, top, RingMenu.TERMINAL_X, RingMenu.TERMINAL_Y);
		bay(g, left, top, RingMenu.SIGNAL_X, RingMenu.SIGNAL_Y);
		if (status.worn()) {
			ART.draw(g, left, top, SOCKET, online ? tick : 0);
		}
		if (online && tick % 30 < 22) {
			ART.draw(g, left, top, TITLE_LED, tick);
		}
		signal(g, left, top, online);
		energy(g, left, top, tick, status);
		if (status.canLockdown()) {
			ART.pulse(g, left, top, LOCK_LED, tick, status.lockdown() ? 14 : 40, 40, 255);
		}
		for (Band band : BANDS) {
			ART.band(g, left, top, band, tick);
		}
	}

	/** The painted frame of the lower left card bay, whose slot is at 31, 85, around the slot at x, y. */
	private static void bay(GuiGraphicsExtractor g, int left, int top, int x, int y) {
		ART.again(g, left, top, 27, 81, 24, 24, x - 4, y - 4);
	}

	/** Dark readouts for the first moment and the picture tears, over slots and labels. */
	static void foreground(GuiGraphicsExtractor g, int left, int top, int tick) {
		ART.foreground(g, left, top, BOOT, BOOT_TEAR, TEAR, TEAR_EVERY, tick);
	}

	/** Five signal bars, all lit while online. */
	private static void signal(GuiGraphicsExtractor g, int left, int top, boolean online) {
		for (int bar = 0; bar < 5; bar++) {
			int x = left + 287 + bar * 4;
			int height = 3 + bar * 2;
			g.fill(x, top + 33 - height, x + 3, top + 33, online ? Look.CYAN_MID : Look.CYAN_OFF);
		}
	}

	private static void energy(GuiGraphicsExtractor g, int left, int top, int tick, RingStatusPayload status) {
		int lit = (int) Math.round(fraction(status) * SEGMENTS);
		for (int segment = 0; segment < lit; segment++) {
			int x = left + SEGMENT_X + segment * 6;
			int y = top + SEGMENT_Y;
			g.fill(x, y, x + 5, y + 9, Look.FLUIX);
			g.fill(x, y, x + 5, y + 1, Look.FLUIX_LIGHT);
			g.fill(x + 4, y + 1, x + 5, y + 9, Look.FLUIX_SHADE);
			if (segment == lit - 1) {
				// The last segment breathes.
				int alpha = (int) (100 + 100 * Math.sin(2 * Math.PI * tick / 24));
				g.fill(x, y, x + 5, y + 9, alpha << 24 | Look.FLUIX_LIGHT & 0xFFFFFF);
			}
		}
	}

	/** How full the worn ring's battery is, 0 to 1. */
	static double fraction(RingStatusPayload status) {
		if (!status.worn()) {
			return 0;
		}
		return status.creative() ? 1
				: status.maxEnergy() <= 0 ? 0 : Math.clamp(status.energy() / status.maxEnergy(), 0, 1);
	}
}
