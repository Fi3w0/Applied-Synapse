package com.fiw.synapse.client.hud.draw;

import java.util.HashMap;
import java.util.Map;

import org.joml.Matrix3x2f;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

import appeng.api.stacks.AEKey;
import appeng.client.api.AEKeyRendering;

/**
 * What the visor's parts draw on: lines and shapes, outlined text, pixel icons and items, in
 * the order they are asked for. {@link #fade} and {@link #lean} nest.
 */
public final class HudCanvas {
	private static final int BACK = 0x99050912;
	/** Where the dark copies behind a text lie. */
	private static final float[][] EDGE = { { 0.8F, 0.8F }, { -0.7F, 0 }, { 0, -0.7F }, { 0.8F, 0 }, { 0, 0.8F } };
	private static final float SMALLEST = 0.6F;
	private static final String ELLIPSIS = "\u2026";
	private static final int MAX_LABELS = 256;
	/**
	 * The short texts of the last frames. A text puts its letters in order (Arabic, Hebrew) when it is first drawn
	 * and keeps the result, so the same words must be the same object on the next frame. Render thread only.
	 */
	private static final Map<String, Component> LABELS = new HashMap<>();

	public final GuiGraphicsExtractor graphics;
	public final int width;
	public final int height;
	private final Font font = Minecraft.getInstance().font;
	private final HudMesh mesh;
	private float alpha = 1;

	/** {@code mesh} belongs to the layer, which reuses it every frame. */
	public HudCanvas(GuiGraphicsExtractor graphics, HudMesh mesh) {
		this.graphics = graphics;
		this.mesh = mesh.begin(1);
		width = graphics.guiWidth();
		height = graphics.guiHeight();
	}

	/** Everything {@code content} draws is this much visible. */
	public void fade(float amount, Runnable content) {
		if (amount < 0.02F) {
			return;
		}
		float before = alpha;
		alpha *= Math.min(1, amount);
		mesh.alpha(alpha);
		content.run();
		alpha = before;
		mesh.alpha(alpha);
	}

	/** {@code content} draws from this corner, on a surface that drops by {@code slope} per pixel to the right. */
	public void lean(float x, float y, float slope, Runnable content) {
		flush();
		graphics.pose().pushMatrix();
		graphics.pose().mul(new Matrix3x2f(1, slope, 0, 1, x, y));
		content.run();
		flush();
		graphics.pose().popMatrix();
	}

	/** Hands over the lines drawn so far; what comes next lies over them. */
	public void flush() {
		mesh.submit(graphics);
	}

	/** For strokes and glows. They land under any text or icon drawn after them. */
	public HudMesh mesh() {
		return mesh;
	}

	public void rect(float x, float y, float width, float height, int color) {
		mesh.rect(x, y, width, height, color);
	}

	public void icon(HudIcon icon, float x, float y) {
		flush();
		icon.draw(graphics, x, y, alpha);
	}

	/** An item at its real size around this point. Items cannot fade, so it comes in halfway. */
	public void item(ItemStack stack, float x, float y) {
		if (alpha < 0.5F) {
			return;
		}
		flush();
		graphics.pose().pushMatrix();
		graphics.pose().translate(x - 8, y - 8);
		graphics.fakeItem(stack, 0, 0);
		graphics.pose().popMatrix();
	}

	/** An item, a fluid or whatever else a network stores, like {@link #item}. */
	public void key(AEKey what, float x, float y) {
		if (alpha < 0.5F) {
			return;
		}
		flush();
		graphics.pose().pushMatrix();
		graphics.pose().translate(x - 8, y - 8);
		AEKeyRendering.drawInGui(Minecraft.getInstance(), graphics, 0, 0, what);
		graphics.pose().popMatrix();
	}

	public float width(String text, float size) {
		return (font.width(text) - 1) * size;
	}

	public float width(Component text, float size) {
		return (font.width(text) - 1) * size;
	}

	public void left(String text, float x, float y, float size, int color) {
		text(label(text), x, y, size, color);
	}

	public void center(String text, float x, float y, float size, int color) {
		text(label(text), x - width(text, size) / 2, y, size, color);
	}

	/** Shrinks a text that is too long, and cuts it when that is not enough. Returns the width used. */
	public float fit(Component text, float x, float y, float room, float size, int color) {
		float full = width(text, 1);
		float fitting = Math.clamp(room / Math.max(1, full), SMALLEST, size);
		Component shown = text;
		if (full * fitting > room + 0.5F) {
			int left = Math.max(0, (int) (room / fitting) - font.width(ELLIPSIS));
			shown = label(font.substrByWidth(text, left).getString(Integer.MAX_VALUE) + ELLIPSIS);
		}
		// A smaller text stays in the middle of its line.
		text(shown, x, y + 3.5F * (size - fitting), fitting, color);
		return width(shown, fitting);
	}

	/** This text, the same object as on the last frame. */
	public static Component label(String text) {
		if (LABELS.size() >= MAX_LABELS) {
			// Mostly numbers that went by.
			LABELS.clear();
		}
		return LABELS.computeIfAbsent(text, Component::literal);
	}

	private void text(Component text, float x, float y, float size, int color) {
		if (alpha < 0.05F) {
			return;
		}
		flush();
		var pose = graphics.pose();
		pose.pushMatrix();
		pose.translate(x, y);
		pose.scale(size);
		int back = HudMesh.fade(BACK, alpha);
		for (float[] edge : EDGE) {
			pose.pushMatrix();
			pose.translate(edge[0], edge[1]);
			graphics.text(font, text, 0, 0, back, false);
			pose.popMatrix();
		}
		graphics.text(font, text, 0, 0, HudMesh.fade(color, alpha), false);
		pose.popMatrix();
	}
}
