package com.fiw.synapse.client.hud.draw;

import java.nio.FloatBuffer;
import java.util.HashMap;
import java.util.Map;


import com.mojang.math.Matrix4f;

import com.fiw.synapse.client.compat.GuiGraphics;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

import appeng.api.client.AEStackRendering;
import appeng.api.stacks.AEKey;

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

	public final GuiGraphics graphics;
	public final int width;
	public final int height;
	private final Font font = Minecraft.getInstance().font;
	private final HudMesh mesh;
	private float alpha = 1;

	/** {@code mesh} belongs to the layer, which reuses it every frame. */
	public HudCanvas(GuiGraphics graphics, HudMesh mesh) {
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
		graphics.pose().pushPose();
		Matrix4f leaning = new Matrix4f();
		leaning.loadTransposed(FloatBuffer.wrap(new float[] { 1, 0, 0, x, slope, 1, 0, y, 0, 0, 1, 0, 0, 0, 0, 1 }));
		graphics.pose().mulPoseMatrix(leaning);
		content.run();
		flush();
		graphics.pose().popPose();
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
		graphics.pose().pushPose();
		graphics.pose().translate(x - 8, y - 8, 0);
		graphics.renderFakeItem(stack, 0, 0);
		graphics.pose().popPose();
	}

	/** An item, a fluid or whatever else a network stores, like {@link #item}. */
	public void key(AEKey what, float x, float y) {
		if (alpha < 0.5F) {
			return;
		}
		flush();
		graphics.pose().pushPose();
		graphics.pose().translate(x - 8, y - 8, 0);
		graphics.renderKey(what, 0, 0);
		graphics.pose().popPose();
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
		float fitting = com.fiw.synapse.Numbers.clamp(room / Math.max(1, full), SMALLEST, size);
		Component shown = text;
		if (full * fitting > room + 0.5F) {
			int left = Math.max(0, (int) (room / fitting) - font.width(ELLIPSIS));
			shown = label(font.substrByWidth(text, left).getString() + ELLIPSIS);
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
		pose.pushPose();
		pose.translate(x, y, 0);
		pose.scale(size, size, 1);
		int back = HudMesh.fade(BACK, alpha);
		int front = HudMesh.fade(color, alpha);
		// As one batch: otherwise each of the six copies is a draw call of its own.
		graphics.drawManaged(() -> {
			for (float[] edge : EDGE) {
				pose.pushPose();
				pose.translate(edge[0], edge[1], 0);
				graphics.drawString(font, text, 0, 0, back, false);
				pose.popPose();
			}
			graphics.drawString(font, text, 0, 0, front, false);
		});
		pose.popPose();
	}
}
