package com.fiw.synapse.client.security;

import com.fiw.synapse.client.look.ScreenArt;
import com.fiw.synapse.client.look.ScreenArt.Band;
import com.fiw.synapse.client.look.ScreenArt.Sprite;

import net.minecraft.client.gui.GuiGraphicsExtractor;

/** The Security Station's picture and what moves on it. */
final class StationScreenArt {
	static final int WIDTH = 360;
	static final int HEIGHT = 226;
	private static final ScreenArt ART = new ScreenArt("me_security_station", WIDTH, HEIGHT, 1908, 207);
	private static final Sprite IRIS = new Sprite(311, 19, 15, 7, 0, 0, 16, 3);
	private static final Sprite RECORDING = Sprite.still(327, 7, 5, 5, 241, 0);
	private static final Sprite LAMP = Sprite.still(312, 167, 13, 13, 247, 0);
	private static final Sprite STRIPES = new Sprite(21, 163, 318, 22, 0, 14, 6, 2);
	private static final Sprite NEWEST = Sprite.still(184, 81, 152, 18, 0, 37);
	private static final Band[] BANDS = {
			new Band(Sprite.still(22, 48, 148, 6, 153, 37), 56),
			new Band(Sprite.still(22, 112, 148, 6, 599, 37), 44),
			new Band(Sprite.still(182, 66, 156, 6, 1045, 37), 90) };
	private static final Sprite[] BOOT = {
			new Sprite(22, 48, 148, 56, 302, 37, 2, 4),
			new Sprite(22, 112, 148, 44, 748, 37, 2, 4),
			new Sprite(182, 66, 156, 90, 1202, 37, 2, 4) };
	private static final Sprite BOOT_TEAR = new Sprite(15, 64, 254, 78, 0, 128, 3, 1);
	private static final Sprite TEAR = new Sprite(4, 66, 255, 52, 763, 128, 2, 1);
	private static final int TEAR_EVERY = 260;

	private StationScreenArt() {
	}

	/**
	 * @param watching the station guards its network: the eye looks around and records
	 * @param locked lockdown is on: the stripes crawl and the lamp beats
	 * @param flashNewest the log is at its top and has a line to point out
	 */
	static void background(GuiGraphicsExtractor g, int left, int top, int tick, boolean watching, boolean locked,
			boolean flashNewest) {
		ART.base(g, left, top);
		ART.draw(g, left, top, IRIS, watching ? tick : 0);
		if (watching && tick % 20 < 10) {
			ART.draw(g, left, top, RECORDING, tick);
		}
		if (locked) {
			ART.draw(g, left, top, STRIPES, tick);
			ART.pulse(g, left, top, LAMP, tick, 16, 0, 230);
		}
		if (flashNewest && tick >= 14 && tick < 60) {
			ART.pulse(g, left, top, NEWEST, tick, 30, 0, 160);
		}
		for (Band band : BANDS) {
			ART.band(g, left, top, band, tick);
		}
	}

	/** Dark readouts for the first moment and the picture tears, over the text. */
	static void foreground(GuiGraphicsExtractor g, int left, int top, int tick) {
		ART.foreground(g, left, top, BOOT, BOOT_TEAR, TEAR, TEAR_EVERY, tick);
	}
}
