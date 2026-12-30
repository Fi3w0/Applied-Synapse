package com.fiw.synapse.client.hud.draw;

import java.util.Arrays;
import java.util.function.BiConsumer;

import org.joml.Matrix3x2f;

import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import com.mojang.blaze3d.vertex.VertexConsumer;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.render.TextureSetup;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.state.gui.GuiElementRenderState;
import net.minecraft.util.Mth;

/**
 * Smooth lines, arcs and glows for the HUD, as one batch of coloured triangles. Every edge
 * fades out over one screen pixel, so curves stay clean at any GUI scale without textures,
 * shaders or multisampling. Each layer keeps one and calls {@link #begin} every frame, so its
 * buffers grow only once. Draw into it, then {@link #submit} it. What was submitted is read from
 * the same buffers when the GUI is drawn, which is always before the next frame begins.
 */
public final class HudMesh {
	/** Hands a mesh to the GUI renderer; the loader fills it in. */
	public static BiConsumer<GuiGraphicsExtractor, GuiElementRenderState> sink = (graphics, state) -> {
	};
	/** How the light of a glow falls off from the middle outwards. */
	private static final float[] FALLOFF = { 1, 0.55F, 0.24F, 0.07F, 0 };

	/** The edge of a shade: how much is left of it at each share of its half width. */
	private static final float[] EDGE = { 1, 0.92F, 0.6F, 0.2F, 0 };
	private static final float[] EDGE_AT = { 0, 0.45F, 0.7F, 0.88F, 1 };

	/** Size of one screen pixel in the units drawn in. */
	private static float pixel = 1;
	private float[] xy = new float[4096];
	private int[] colors = new int[2048];
	private int count;
	/** First vertex that was not submitted yet. */
	private int start;
	private float alpha = 1;

	/** A colour along a line; {@code t} runs from 0 to 1. */
	public interface Shade {
		int at(float t);
	}

	/** Empties it for a new frame drawn at this scale on top of the GUI scale. */
	public HudMesh begin(float scale) {
		pixel = 1 / Math.max(0.1F, Minecraft.getInstance().getWindow().getGuiScale() * scale);
		count = 0;
		start = 0;
		return alpha(1);
	}

	/** Everything drawn after this is this much visible. */
	public HudMesh alpha(float value) {
		alpha = Math.clamp(value, 0, 1);
		return this;
	}

	public static int fade(int color, float amount) {
		if (amount >= 1) {
			return color;
		}
		return (int) ((color >>> 24) * Math.max(0, amount) + 0.5F) << 24 | color & 0xFFFFFF;
	}

	public void stroke(HudPath path, float width, int color) {
		stroke(path, width, t -> color);
	}

	/** A line with soft edges and soft ends. */
	public void stroke(HudPath path, float width, Shade shade) {
		if (alpha <= 0) {
			return;
		}
		// Thinner than a pixel is drawn a pixel wide and paler.
		float strength = Math.min(1, width / pixel);
		float half = Math.max(width, pixel) / 2;
		float inner = half - pixel / 2;
		float outer = half + pixel / 2;
		int last = path.size() - 1;
		int before = fade(shade.at(0), strength);
		if (!path.closed) {
			cap(path, 0, inner, before, 1);
		}
		for (int i = 0; i < last; i++) {
			int after = fade(shade.at((i + 1) / (float) last), strength);
			strip(path, i, -outer, -inner, 0, 1, before, after);
			// A line one pixel wide is only its soft edges.
			if (inner > 0) {
				strip(path, i, -inner, inner, 1, 1, before, after);
			}
			strip(path, i, inner, outer, 1, 0, before, after);
			before = after;
		}
		if (!path.closed) {
			cap(path, last, inner, before, -1);
		}
	}

	/** The same for one straight piece, which needs no path. Most of the HUD is made of these. */
	public void line(float x0, float y0, float x1, float y1, float width, int color) {
		if (alpha <= 0) {
			return;
		}
		int shown = fade(color, Math.min(1, width / pixel));
		int clear = fade(shown, 0);
		float half = Math.max(width, pixel) / 2;
		float inner = half - pixel / 2;
		float outer = half + pixel / 2;
		float length = Math.max(1e-4F, (float) Math.sqrt((x1 - x0) * (x1 - x0) + (y1 - y0) * (y1 - y0)));
		float nx = -(y1 - y0) / length;
		float ny = (x1 - x0) / length;
		// One pixel along the line, for the soft ends.
		float ex = ny * pixel;
		float ey = -nx * pixel;
		float ix = nx * inner;
		float iy = ny * inner;
		float ox = nx * outer;
		float oy = ny * outer;
		quad(x0 - ix, y0 - iy, shown, x0 + ix, y0 + iy, shown, x0 + ix - ex, y0 + iy - ey, clear, x0 - ix - ex,
				y0 - iy - ey, clear);
		quad(x0 - ox, y0 - oy, clear, x0 - ix, y0 - iy, shown, x1 - ix, y1 - iy, shown, x1 - ox, y1 - oy, clear);
		if (inner > 0) {
			quad(x0 - ix, y0 - iy, shown, x0 + ix, y0 + iy, shown, x1 + ix, y1 + iy, shown, x1 - ix, y1 - iy, shown);
		}
		quad(x0 + ix, y0 + iy, shown, x0 + ox, y0 + oy, clear, x1 + ox, y1 + oy, clear, x1 + ix, y1 + iy, shown);
		quad(x1 - ix, y1 - iy, shown, x1 + ix, y1 + iy, shown, x1 + ix + ex, y1 + iy + ey, clear, x1 - ix + ex,
				y1 - iy + ey, clear);
	}

	/** Light around a line, strongest on it, gone at {@code radius}. */
	public void glow(HudPath path, float radius, Shade shade) {
		if (alpha <= 0) {
			return;
		}
		int last = path.size() - 1;
		int rings = FALLOFF.length - 1;
		for (int i = 0; i < last; i++) {
			int before = shade.at(i / (float) last);
			int after = shade.at((i + 1) / (float) last);
			for (int ring = 0; ring < rings; ring++) {
				float from = radius * ring / rings;
				float to = radius * (ring + 1) / rings;
				strip(path, i, from, to, FALLOFF[ring], FALLOFF[ring + 1], before, after);
				strip(path, i, -to, -from, FALLOFF[ring + 1], FALLOFF[ring], before, after);
			}
		}
	}

	public void glow(HudPath path, float radius, int color) {
		glow(path, radius, t -> color);
	}

	/** A soft shade along a line, as wide as {@code width} says at each point and with no hard edge. */
	public void shade(HudPath path, HudPath.Curve width, Shade shade) {
		if (alpha <= 0) {
			return;
		}
		int last = path.size() - 1;
		for (int i = 0; i < last; i++) {
			int before = shade.at(i / (float) last);
			int after = shade.at((i + 1) / (float) last);
			float w0 = width.at(i / (float) last) / 2;
			float w1 = width.at((i + 1) / (float) last) / 2;
			for (int ring = 0; ring < EDGE.length - 1; ring++) {
				float from = EDGE_AT[ring];
				float to = EDGE_AT[ring + 1];
				for (int side = -1; side <= 1; side += 2) {
					quad(px(path, i, side * from * w0), py(path, i, side * from * w0), fade(before, EDGE[ring]),
							px(path, i, side * to * w0), py(path, i, side * to * w0), fade(before, EDGE[ring + 1]),
							px(path, i + 1, side * to * w1), py(path, i + 1, side * to * w1), fade(after, EDGE[ring + 1]),
							px(path, i + 1, side * from * w1), py(path, i + 1, side * from * w1), fade(after, EDGE[ring]));
				}
			}
		}
	}

	private static float px(HudPath path, int i, float offset) {
		return path.x[i] + path.nx[i] * offset;
	}

	private static float py(HudPath path, int i, float offset) {
		return path.y[i] + path.ny[i] * offset;
	}

	/** A round light. */
	public void glow(float cx, float cy, float radius, int color) {
		int rings = FALLOFF.length - 1;
		int steps = steps(radius);
		for (int ring = 0; ring < rings; ring++) {
			ring(cx, cy, radius * ring / rings, radius * (ring + 1) / rings, steps, fade(color, FALLOFF[ring]),
					fade(color, FALLOFF[ring + 1]));
		}
	}

	public void disc(float cx, float cy, float radius, int color) {
		float inner = Math.max(0, radius - pixel / 2);
		int steps = steps(radius);
		ring(cx, cy, 0, inner, steps, color, color);
		ring(cx, cy, inner, radius + pixel / 2, steps, color, fade(color, 0));
	}

	/** Corners of a round shape. Rings that touch need the same number, or their seams show. */
	private static int steps(float radius) {
		return Math.clamp((int) (radius * 2.4F), 12, 48);
	}

	private void ring(float cx, float cy, float inner, float outer, int steps, int innerColor, int outerColor) {
		float cos = 1;
		float sin = 0;
		for (int i = 1; i <= steps; i++) {
			double angle = Math.PI * 2 * i / steps;
			float nextCos = Mth.cos(angle);
			float nextSin = Mth.sin(angle);
			quad(cx + cos * inner, cy + sin * inner, innerColor, cx + cos * outer, cy + sin * outer, outerColor,
					cx + nextCos * outer, cy + nextSin * outer, outerColor, cx + nextCos * inner, cy + nextSin * inner,
					innerColor);
			cos = nextCos;
			sin = nextSin;
		}
	}

	/** A filled shape around its middle (x, y pairs, not repeated at the end), with soft edges. */
	public void shape(int color, float... points) {
		int corners = points.length / 2;
		float cx = 0;
		float cy = 0;
		for (int i = 0; i < corners; i++) {
			cx += points[2 * i] / corners;
			cy += points[2 * i + 1] / corners;
		}
		float[] closed = Arrays.copyOf(points, points.length + 2);
		closed[points.length] = points[0];
		closed[points.length + 1] = points[1];
		for (int i = 0; i < corners; i++) {
			quad(cx, cy, color, closed[2 * i], closed[2 * i + 1], color, closed[2 * i + 2], closed[2 * i + 3], color,
					cx, cy, color);
		}
		stroke(HudPath.line(closed), pixel, color);
	}

	/** An upright box with soft edges. */
	public void rect(float x, float y, float width, float height, int color) {
		if (width <= 0 || height <= 0) {
			return;
		}
		if (width >= height) {
			line(x, y + height / 2, x + width, y + height / 2, height, color);
		} else {
			line(x + width / 2, y, x + width / 2, y + height, width, color);
		}
	}

	/** A box that changes from one colour at the top to another at the bottom. */
	public void gradient(float x, float y, float width, float height, int top, int bottom) {
		float right = x + width;
		float low = y + height;
		quad(x, y - pixel, fade(top, 0), right, y - pixel, fade(top, 0), right, y, top, x, y, top);
		quad(x, y, top, right, y, top, right, low, bottom, x, low, bottom);
		quad(x, low, bottom, right, low, bottom, right, low + pixel, fade(bottom, 0), x, low + pixel, fade(bottom, 0));
	}

	private void strip(HudPath path, int i, float from, float to, float fromAlpha, float toAlpha, int before,
			int after) {
		int j = i + 1;
		quad(px(path, i, from), py(path, i, from), fade(before, fromAlpha),
				px(path, i, to), py(path, i, to), fade(before, toAlpha),
				px(path, j, to), py(path, j, to), fade(after, toAlpha),
				px(path, j, from), py(path, j, from), fade(after, fromAlpha));
	}

	/** One pixel of fade past an end of the line. */
	private void cap(HudPath path, int i, float inner, int color, int direction) {
		int other = i + direction;
		float dx = path.x[i] - path.x[other];
		float dy = path.y[i] - path.y[other];
		float length = Math.max(1e-4F, (float) Math.sqrt(dx * dx + dy * dy));
		dx = dx / length * pixel;
		dy = dy / length * pixel;
		float ax = px(path, i, -inner);
		float ay = py(path, i, -inner);
		float bx = px(path, i, inner);
		float by = py(path, i, inner);
		int clear = fade(color, 0);
		quad(ax, ay, color, bx, by, color, bx + dx, by + dy, clear, ax + dx, ay + dy, clear);
	}

	private void quad(float x0, float y0, int c0, float x1, float y1, int c1, float x2, float y2, int c2, float x3,
			float y3, int c3) {
		if ((c0 | c1 | c2 | c3) >>> 24 == 0) {
			return;
		}
		// The GUI pipeline draws one side only: turn quads that face away.
		boolean turned = (x2 - x0) * (y3 - y1) - (x3 - x1) * (y2 - y0) > 0;
		vertex(x0, y0, c0);
		vertex(turned ? x3 : x1, turned ? y3 : y1, turned ? c3 : c1);
		vertex(x2, y2, c2);
		vertex(turned ? x1 : x3, turned ? y1 : y3, turned ? c1 : c3);
	}

	private void vertex(float x, float y, int color) {
		if (count == colors.length) {
			xy = Arrays.copyOf(xy, xy.length * 2);
			colors = Arrays.copyOf(colors, colors.length * 2);
		}
		xy[2 * count] = x;
		xy[2 * count + 1] = y;
		colors[count++] = fade(color, alpha);
	}

	/** Draws everything collected since the last time under the graphics' current pose. */
	public void submit(GuiGraphicsExtractor graphics) {
		if (count == start) {
			return;
		}
		float left = Float.MAX_VALUE;
		float top = Float.MAX_VALUE;
		float right = -Float.MAX_VALUE;
		float bottom = -Float.MAX_VALUE;
		for (int i = start; i < count; i++) {
			left = Math.min(left, xy[2 * i]);
			right = Math.max(right, xy[2 * i]);
			top = Math.min(top, xy[2 * i + 1]);
			bottom = Math.max(bottom, xy[2 * i + 1]);
		}
		Matrix3x2f pose = new Matrix3x2f(graphics.pose());
		int x = (int) Math.floor(left);
		int y = (int) Math.floor(top);
		ScreenRectangle bounds = new ScreenRectangle(x, y, (int) Math.ceil(right) - x, (int) Math.ceil(bottom) - y)
				.transformMaxBounds(pose);
		sink.accept(graphics, new Batch(pose, xy, colors, start, count, bounds));
		start = count;
	}

	/** A stretch of the mesh's buffers. A buffer that had to grow since leaves its old one here. */
	private record Batch(Matrix3x2f pose, float[] xy, int[] colors, int from, int to, ScreenRectangle bounds)
			implements GuiElementRenderState {
		@Override
		public void buildVertices(VertexConsumer consumer) {
			for (int i = from; i < to; i++) {
				consumer.addVertexWith2DPose(pose, xy[2 * i], xy[2 * i + 1]).setColor(colors[i]);
			}
		}

		@Override
		public RenderPipeline pipeline() {
			return RenderPipelines.GUI;
		}

		@Override
		public TextureSetup textureSetup() {
			return TextureSetup.noTexture();
		}

		@Override
		public ScreenRectangle scissorArea() {
			return null;
		}
	}
}
