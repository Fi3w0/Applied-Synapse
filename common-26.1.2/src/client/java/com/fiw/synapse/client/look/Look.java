package com.fiw.synapse.client.look;

import com.fiw.synapse.client.TextFit;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;

/**
 * Colours and small drawings of the machine screens: white
 * controller plating, dark readouts with certus cyan text, fluix purple, magenta and amber.
 */
public final class Look {
	public static final int OUTLINE = 0xFF2A2938;
	public static final int NAVY = 0xFF413F54;
	public static final int WHITE = 0xFFFAFAFC;
	public static final int CYAN = 0xFFAEF6FF;
	public static final int CYAN_MID = 0xFF5AA6C4;
	public static final int CYAN_DIM = 0xFF3D7A8E;
	public static final int CYAN_OFF = 0xFF2B5868;
	public static final int CYAN_GLOW = 0x3C3FD8FF;
	public static final int FLUIX = 0xFF915DCD;
	public static final int FLUIX_LIGHT = 0xFFE9C2FF;
	public static final int FLUIX_SHADE = 0xFF6A4496;
	public static final int MAGENTA = 0xFFFF4FC0;
	public static final int MAGENTA_DARK = 0xFF8A1F6A;
	public static final int AMBER = 0xFFF2A81D;
	public static final int AMBER_DIM = 0xFFA8946C;
	public static final int GREEN = 0xFF7DFFA0;
	public static final int RED = 0xFFFF5A6C;
	public static final int HOVER = 0x303FD8FF;

	private Look() {
	}

	/** One line of text that glows like a CRT readout. */
	public static void glow(GuiGraphicsExtractor g, Font font, Component text, int x, int y, int width, int height,
			int color, int glow, TextFit.Align align) {
		TextFit.box(g, font, text, x - 1, y, width, height, glow, align);
		TextFit.box(g, font, text, x + 1, y, width, height, glow, align);
		TextFit.box(g, font, text, x, y - 1, width, height, glow, align);
		TextFit.box(g, font, text, x, y + 1, width, height, glow, align);
		TextFit.box(g, font, text, x, y, width, height, color, align);
	}

	/** A thin scroll bar, only when the list is longer than its window. */
	public static void scrollBar(GuiGraphicsExtractor g, int x, int y, int height, int offset, int rows, int size) {
		if (size <= rows) {
			return;
		}
		int thumb = Math.max(4, height * rows / size);
		int top = y + (height - thumb) * offset / (size - rows);
		g.fill(x, y, x + 1, y + height, CYAN_OFF);
		g.fill(x, top, x + 1, top + thumb, CYAN);
	}

	/** The magenta button of a readout, for a 9 pixel high label at (x + 2, y + 2). */
	public static void chip(GuiGraphicsExtractor g, int x, int y, int width, int height, boolean bright) {
		g.fill(x - 1, y - 1, x + width + 1, y + height + 1, OUTLINE);
		g.fill(x, y, x + width, y + height, bright ? 0xFFB02A88 : MAGENTA_DARK);
		g.fill(x, y, x + width, y + 1, MAGENTA);
	}
}
