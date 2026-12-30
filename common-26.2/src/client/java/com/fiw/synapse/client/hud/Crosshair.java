package com.fiw.synapse.client.hud;

import java.util.ArrayList;
import java.util.List;

import com.fiw.synapse.client.hud.draw.HudCanvas;
import com.fiw.synapse.client.hud.draw.HudMesh;
import com.fiw.synapse.client.hud.draw.HudPath;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.debug.DebugScreenEntries;
import net.minecraft.util.Mth;

/**
 * The crosshair: four thin corners tell what the player aims at, and a small lens inside them
 * shows how it is doing. With nothing to tell it is a faint dot.
 */
final class Crosshair {
	private static final float LINE = 0.667F;
	private static final float FRAME = 5;
	/** Length of a corner's arms. */
	private static final float ARM = 1.8F;
	private static final float LENS = 2.9F;
	/** Size of one pixel of the small signs, at least. */
	private static final float SIGN = 0.667F;
	private static final String[] BOLT = { "011", "110", "011", "110" };
	private static final String[] LIST = { "1111", "0000", "1110", "0000", "1111" };
	private static final String[] LEAF = { "10001", "11011", "01110", "00100" };
	private static final String[] BANG = { "1", "1", "1", "0", "1" };

	private record Line(HudPath path, float width, int color) {
	}

	private record Dot(float x, float y, float radius, float edge, int color, float back) {
	}

	private final float cx;
	private final float cy;
	private final List<Line> lines = new ArrayList<>();
	private final List<Dot> dots = new ArrayList<>();
	/** Screen pixels per unit. */
	private final int scale;
	private int signColor;
	private String[] sign;

	private Crosshair(float cx, float cy, int scale) {
		this.scale = scale;
		this.cx = cx;
		this.cy = cy;
	}

	static void draw(HudCanvas canvas, Minecraft minecraft, float partial) {
		if (!minecraft.options.getCameraType().isFirstPerson()
				|| minecraft.debugEntries.isCurrentlyEnabled(DebugScreenEntries.THREE_DIMENSIONAL_CROSSHAIR)) {
			return;
		}
		var window = minecraft.getWindow();
		int scale = window.getGuiScale();
		Crosshair crosshair = new Crosshair(window.getWidth() / 2 / (float) scale, window.getHeight() / 2 / (float) scale, scale);
		crosshair.collect(AimFinder.find(minecraft, partial));
		crosshair.paint(canvas.mesh());
	}

	private void collect(Aim.Now now) {
		float time = HudMotion.time();
		if (now.aim() != Aim.BREAKING) {
			HudMotion.reset("breaking");
		}
		switch (now.aim()) {
			case NONE -> dot(HudPalette.ICE, 0.55F);
			case GOOD -> plain(HudPalette.HOLO, HudPalette.ICE, 1);
			case BAD -> {
				frame(HudPalette.RED, 1);
				lens(HudPalette.RED, 0.45F);
				line(HudPalette.RED, -1.6F, -1.6F, 1.6F, 1.6F);
				line(HudPalette.RED, 1.6F, -1.6F, -1.6F, 1.6F);
			}
			case BREAKING -> filling(HudPalette.HOLO, 0.28F, HudMotion.ease("breaking", now.progress()), HudPalette.ICE);
			case MOB -> {
				frame(HudPalette.PINK, 0.8F);
				for (int x = -1; x <= 1; x += 2) {
					for (int y = -1; y <= 1; y += 2) {
						line(HudPalette.PINK, x * 4.6F, y * 4.6F, x * 6.6F, y * 6.6F);
					}
				}
				dot(HudPalette.PINK, 1);
			}
			case CHARGING -> filling(HudPalette.PINK, 0.25F, now.progress(), HudPalette.PINK);
			case DRAWING -> {
				int color = now.progress() > 0.95F ? HudPalette.WHITE : HudPalette.WARN;
				frame(color, 1.35F - 0.7F * now.progress());
				lens(color, 0.45F);
				dot(HudPalette.WARN, 1);
			}
			case PLACE -> {
				frame(HudMesh.fade(HudPalette.ICE, 0.9F), 1);
				lens(HudPalette.ICE, 0.4F);
				line(HudPalette.ICE, -2.4F, 0, 2.4F, 0);
				line(HudPalette.ICE, 0, -2.4F, 0, 2.4F);
			}
			case USE -> {
				brackets(HudPalette.AMBER);
				dot(HudPalette.AMBER, 1);
			}
			case DEVICE -> plain(HudPalette.LILA, HudPalette.LILA, 1);
			case DEVICE_ONLINE -> {
				plain(HudPalette.LILA, HudPalette.LILA, 1);
				nodes(HudPalette.WHITE);
			}
			case DEVICE_NO_POWER -> {
				frame(HudMesh.fade(HudPalette.GREY, 0.75F), 1);
				lens(HudPalette.GREY, 0.34F);
				nodes(HudMesh.fade(HudPalette.GREY, 0.8F));
				dot(HudPalette.GREY, 0.5F);
				sign(BOLT, HudPalette.RED);
			}
			case DEVICE_NO_CHANNEL -> {
				frame(HudPalette.LILA, 1);
				lens(HudPalette.LILA, 0.3F, 0.95F);
				node(0, HudPalette.LILA);
				node(1, HudMesh.fade(HudPalette.AMBER, Mth.sin(time * 8) > 0 ? 1 : 0.25F));
				node(2, HudPalette.LILA);
				node(3, HudPalette.LILA);
				dot(HudPalette.LILA, 1);
			}
			case OURS -> {
				frame(HudPalette.LILA, 1);
				lens(HudPalette.HOLO, 1);
				dot(HudPalette.HOLO, 1);
			}
			case TERMINAL -> {
				plain(HudPalette.LILA, HudPalette.LILA, 1);
				sign(LIST, HudPalette.ICE);
			}
			case CRAFTING -> {
				frame(HudPalette.LILA, 1);
				lens(HudPalette.LILA, 0.3F);
				float turn = time * 0.6F % 1;
				lens(HudPalette.LILA, turn, turn + 0.3F);
				dot(HudPalette.LILA, 1);
			}
			case HARVEST -> {
				plain(HudPalette.MINT, HudPalette.MINT, 1);
				sign(LEAF, HudPalette.MINT);
			}
			case PROBLEM -> {
				plain(HudPalette.AMBER, HudPalette.AMBER, 0.6F + 0.4F * Mth.sin(time * 6));
				sign(BANG, HudPalette.AMBER);
			}
		}
	}

	private void plain(int color, int dot, float light) {
		frame(HudMesh.fade(color, light), 1);
		lens(color, 0.45F * light);
		dot(dot, 1);
	}

	private void filling(int color, float rest, float share, int dot) {
		frame(color, 1);
		lens(color, rest);
		if (share > 0.01F) {
			lens(color, 0, share);
		}
		dot(dot, 1);
	}

	private void frame(int color, float size) {
		float width = straight();
		float far = edge(FRAME * size);
		float near = far - ARM * size;
		for (int x = -1; x <= 1; x += 2) {
			for (int y = -1; y <= 1; y += 2) {
				stroke(width, color, x * near, y * far, x * far, y * far, x * far, y * near);
			}
		}
	}

	/** Two square brackets that hold the thing between them. */
	private void brackets(int color) {
		float width = straight();
		float tall = edge(FRAME * 0.9F);
		float far = edge(FRAME * 0.9F + 1.8F);
		float near = far - 2.2F;
		for (int x = -1; x <= 1; x += 2) {
			stroke(width, color, x * near, -tall, x * far, -tall, x * far, tall, x * near, tall);
		}
	}

	private void lens(int color, float light) {
		lines.add(new Line(HudPath.arc(cx, cy, LENS, 0, 360), LINE, HudMesh.fade(color, light)));
	}

	/** Part of the lens, clockwise from the top, in shares of the whole. */
	private void lens(int color, float from, float to) {
		lines.add(new Line(HudPath.arc(cx, cy, LENS, 360 * from - 90, 360 * to - 90), LINE, color));
	}

	/** Upright lines are a whole number of screen pixels wide. */
	private float straight() {
		return Math.max(1, Math.round(LINE * scale)) / (float) scale;
	}

	/** Where such a line lies so that it covers whole pixels, for an outer side about this far out. */
	private float edge(float distance) {
		return (Math.round((distance + LINE / 2) * scale) / (float) scale) - straight() / 2;
	}

	private void line(int color, float... points) {
		stroke(LINE, color, points);
	}

	private void stroke(float width, int color, float... points) {
		for (int i = 0; i < points.length; i += 2) {
			points[i] += cx;
			points[i + 1] += cy;
		}
		lines.add(new Line(HudPath.line(points), width, color));
	}

	private void dot(int color, float light) {
		dots.add(new Dot(cx, cy, 0.6F, 0.45F, HudMesh.fade(color, light), 0.55F * light));
	}

	private void nodes(int color) {
		for (int i = 0; i < 4; i++) {
			node(i, color);
		}
	}

	/** One of the four points on the lens, clockwise from the top. */
	private void node(int side, int color) {
		float x = side == 1 ? LENS : side == 3 ? -LENS : 0;
		float y = side == 0 ? -LENS : side == 2 ? LENS : 0;
		dots.add(new Dot(cx + x, cy + y, 0.65F, 0.45F, color, 0.55F));
	}

	private void sign(String[] rows, int color) {
		sign = rows;
		signColor = color;
	}

	/** All dark edges first, so no edge covers a bright line. */
	private void paint(HudMesh mesh) {
		for (Line line : lines) {
			mesh.stroke(line.path(), line.width() + 0.9F, HudMesh.fade(HudPalette.BACK, 0.5F * (line.color() >>> 24) / 255F));
		}
		for (Dot dot : dots) {
			mesh.disc(dot.x(), dot.y(), dot.radius() + dot.edge(), HudMesh.fade(HudPalette.BACK, dot.back()));
		}
		sign(mesh, HudMesh.fade(HudPalette.BACK, 0.6F), 0.6F);
		for (Line line : lines) {
			mesh.stroke(line.path(), line.width(), line.color());
		}
		for (Dot dot : dots) {
			mesh.disc(dot.x(), dot.y(), dot.radius(), dot.color());
		}
		sign(mesh, signColor, 0);
	}

	private void sign(HudMesh mesh, int color, float edge) {
		if (sign == null) {
			return;
		}
		// Whole screen pixels, or the small shapes blur.
		float cell = Mth.ceil(SIGN * scale) / (float) scale;
		float left = cx + 5;
		float top = cy + 4;
		for (int row = 0; row < sign.length; row++) {
			String cells = sign[row];
			int from = cells.indexOf('1');
			while (from >= 0) {
				int to = cells.indexOf('0', from);
				to = to < 0 ? cells.length() : to;
				mesh.rect(left + (from - edge) * cell, top + (row - edge) * cell, (to - from + 2 * edge) * cell,
						(1 + 2 * edge) * cell, color);
				from = cells.indexOf('1', to);
			}
		}
	}
}
