package com.fiw.synapse.client.look;

import com.fiw.synapse.AppliedSynapse;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;

/**
 * One painted screen: the base picture and the sheet of its animated sprites. Times are client ticks since the screen opened.
 */
public final class ScreenArt {
	/** While the screen "boots", its readouts are dark. */
	private static final int BOOT_TICKS = 12;
	/** The end of the picture tear that follows the boot. */
	private static final int SETTLED = 15;

	/**
	 * A sprite of the sheet and where it goes on the screen.
	 *
	 * @param frames frames side by side in the sheet, each shown for {@code ticks}
	 */
	public record Sprite(int x, int y, int width, int height, int u, int v, int frames, int ticks) {
		public static Sprite still(int x, int y, int width, int height, int u, int v) {
			return new Sprite(x, y, width, height, u, v, 1, 1);
		}
	}

	/** A lit band rolling down a readout that is {@code height} high. */
	public record Band(Sprite sprite, int height) {
	}

	private final Identifier base;
	private final Identifier sheet;
	private final int width;
	private final int height;
	private final int sheetWidth;
	private final int sheetHeight;

	public ScreenArt(String name, int width, int height, int sheetWidth, int sheetHeight) {
		this.base = AppliedSynapse.id("textures/gui/" + name + ".png");
		this.sheet = AppliedSynapse.id("textures/gui/" + name + "_fx.png");
		this.width = width;
		this.height = height;
		this.sheetWidth = sheetWidth;
		this.sheetHeight = sheetHeight;
	}

	public int width() {
		return width;
	}

	public int height() {
		return height;
	}

	public void base(GuiGraphicsExtractor g, int left, int top) {
		g.blit(RenderPipelines.GUI_TEXTURED, base, left, top, 0, 0, width, height, width, height);
	}

	/** Draws a piece of the base picture again somewhere else on it. */
	public void again(GuiGraphicsExtractor g, int left, int top, int fromX, int fromY, int pieceWidth, int pieceHeight, int x,
			int y) {
		g.blit(RenderPipelines.GUI_TEXTURED, base, left + x, top + y, fromX, fromY, pieceWidth, pieceHeight, width, height);
	}

	public void draw(GuiGraphicsExtractor g, int left, int top, Sprite sprite, int tick) {
		draw(g, left, top, sprite, tick, 255);
	}

	public void draw(GuiGraphicsExtractor g, int left, int top, Sprite sprite, int tick, int alpha) {
		int u = sprite.u() + tick / sprite.ticks() % sprite.frames() * sprite.width();
		g.blit(RenderPipelines.GUI_TEXTURED, sheet, left + sprite.x(), top + sprite.y(), u, sprite.v(),
				sprite.width(), sprite.height(), sheetWidth, sheetHeight, alpha << 24 | 0xFFFFFF);
	}

	/** Draws the sprite breathing between two opacities, once every {@code period} ticks. */
	public void pulse(GuiGraphicsExtractor g, int left, int top, Sprite sprite, int tick, int period, int low,
			int high) {
		double wave = 0.5 + 0.5 * Math.sin(2 * Math.PI * tick / period);
		draw(g, left, top, sprite, tick, (int) (low + (high - low) * wave));
	}

	public void band(GuiGraphicsExtractor g, int left, int top, Band band, int tick) {
		Sprite sprite = band.sprite();
		int x = left + sprite.x();
		int y = top + sprite.y();
		g.enableScissor(x, y, x + sprite.width(), y + band.height());
		int down = tick % (band.height() + sprite.height());
		draw(g, left, top + down, sprite, 0);
		g.disableScissor();
	}

	/**
	 * Over slots and labels: the dark readouts while the screen boots, the tear right after that, and a short
	 * one every {@code every} ticks.
	 */
	public void foreground(GuiGraphicsExtractor g, int left, int top, Sprite[] covers, Sprite afterBoot, Sprite now,
			int every, int tick) {
		if (tick < BOOT_TICKS) {
			for (Sprite cover : covers) {
				draw(g, left, top, cover, tick);
			}
		}
		if (tick >= BOOT_TICKS && tick < SETTLED) {
			draw(g, left, top, afterBoot, tick);
		} else if (tick >= every && tick % every < 2) {
			draw(g, left, top, now, tick);
		}
	}
}
