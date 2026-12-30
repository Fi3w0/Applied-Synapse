package com.fiw.synapse.neoforge.clienttest.looks;

import java.util.List;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;

/**
 * Drawing helpers for screen mockups. Every text call takes the room it may use, and text
 * wider than that is written to {@link #overflow} so the scenario can fail on it: the
 * mockups are judged on real font widths, Spanish included.
 */
public final class MockKit {
	/** Vanilla's Unifont, the closest the game has to a console font. */
	private static final Style MONO = Style.EMPTY
			.withFont(new FontDescription.Resource(Identifier.withDefaultNamespace("uniform")));

	public final GuiGraphicsExtractor g;
	public final Font font;
	private final String variant;
	private final List<String> overflow;
	/** Text calls use Unifont while this is set. */
	public boolean mono;
	/** Ticks since the screen opened, for blinking cursors and sweeps. */
	public final int ticks;

	MockKit(GuiGraphicsExtractor g, Font font, String variant, List<String> overflow, int ticks) {
		this.g = g;
		this.font = font;
		this.variant = variant;
		this.overflow = overflow;
		this.ticks = ticks;
	}

	public void fill(int x0, int y0, int x1, int y1, int color) {
		g.fill(x0, y0, x1, y1, color);
	}

	public void rect(int x, int y, int w, int h, int color) {
		g.fill(x, y, x + w, y + h, color);
	}

	public void frame(int x, int y, int w, int h, int color) {
		g.fill(x, y, x + w, y + 1, color);
		g.fill(x, y + h - 1, x + w, y + h, color);
		g.fill(x, y + 1, x + 1, y + h - 1, color);
		g.fill(x + w - 1, y + 1, x + w, y + h - 1, color);
	}

	public void hline(int x0, int x1, int y, int color) {
		g.fill(x0, y, x1, y + 1, color);
	}

	public void vline(int x, int y0, int y1, int color) {
		g.fill(x, y0, x + 1, y1, color);
	}

	public void pixel(int x, int y, int color) {
		g.fill(x, y, x + 1, y + 1, color);
	}

	/** Corner brackets of length {@code len} around a box, the console frame look. */
	public void brackets(int x, int y, int w, int h, int len, int color) {
		hline(x, x + len, y, color);
		vline(x, y, y + len, color);
		hline(x + w - len, x + w, y, color);
		vline(x + w - 1, y, y + len, color);
		hline(x, x + len, y + h - 1, color);
		vline(x, y + h - len, y + h, color);
		hline(x + w - len, x + w, y + h - 1, color);
		vline(x + w - 1, y + h - len, y + h, color);
	}

	public Component c(String text) {
		return mono ? Component.literal(text).withStyle(MONO) : Component.literal(text);
	}

	public int width(String text) {
		return font.width(c(text));
	}

	/** Left-aligned text in {@code room} pixels; returns its width. */
	public int text(String text, int x, int y, int color, int room) {
		int w = width(text);
		if (w > room) {
			overflow.add(variant + ": \"" + text + "\" is " + w + " px in " + room);
		}
		g.text(font, c(text), x, y, color, false);
		return w;
	}

	public void right(String text, int rightX, int y, int color, int room) {
		text(text, rightX - width(text), y, color, room);
	}

	public void centre(String text, int centreX, int y, int color, int room) {
		text(text, centreX - width(text) / 2, y, color, room);
	}

	public void item(ItemStack stack, int x, int y) {
		g.item(stack, x, y);
	}

	public void count(ItemStack stack, int x, int y) {
		g.item(stack, x, y);
		g.itemDecorations(font, stack, x, y);
	}

	/** {@code color} with its alpha replaced. */
	public static int alpha(int color, int alpha) {
		return (alpha << 24) | (color & 0xFFFFFF);
	}
}
