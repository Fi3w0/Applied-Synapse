package com.fiw.synapse.client.hud.draw;

import net.minecraft.util.Mth;

/**
 * A line sampled into points with a normal at each, ready to be drawn with any width. The
 * normal's length carries the miter at corners.
 */
public final class HudPath {
	/** Longest miter, as a multiple of the line's width, so sharp corners do not spike. */
	private static final float MAX_MITER = 1.6F;

	final float[] x;
	final float[] y;
	final float[] nx;
	final float[] ny;
	final boolean closed;

	/** One coordinate of a curve; {@code t} runs from 0 to 1. */
	public interface Curve {
		float at(float t);
	}

	private HudPath(float[] x, float[] y, float[] nx, float[] ny, boolean closed) {
		this.x = x;
		this.y = y;
		this.nx = nx;
		this.ny = ny;
		this.closed = closed;
	}

	int size() {
		return x.length;
	}

	/** Part of a circle. Degrees: 0 is right, 90 is down. */
	public static HudPath arc(float cx, float cy, float radius, float from, float to) {
		int steps = com.fiw.synapse.Numbers.clamp((int) (Math.abs(to - from) / 360F * (18 + radius * 1.6F)), 2, 120);
		float[] x = new float[steps + 1];
		float[] y = new float[steps + 1];
		float[] nx = new float[steps + 1];
		float[] ny = new float[steps + 1];
		for (int i = 0; i <= steps; i++) {
			double angle = Math.toRadians(from + (to - from) * i / steps);
			// Vanilla's table is off by less than a hundredth of a pixel on the largest arc.
			nx[i] = Mth.cos((float) angle);
			ny[i] = Mth.sin((float) angle);
			x[i] = cx + radius * nx[i];
			y[i] = cy + radius * ny[i];
		}
		return new HudPath(x, y, nx, ny, Math.abs(to - from) >= 359.9F);
	}

	public static HudPath curve(int steps, Curve curveX, Curve curveY) {
		float[] x = new float[steps + 1];
		float[] y = new float[steps + 1];
		for (int i = 0; i <= steps; i++) {
			x[i] = curveX.at(i / (float) steps);
			y[i] = curveY.at(i / (float) steps);
		}
		return through(x, y, false);
	}

	/** Straight pieces through x, y pairs; closed when the last point is the first again. */
	public static HudPath line(float... points) {
		int count = points.length / 2;
		float[] x = new float[count];
		float[] y = new float[count];
		for (int i = 0; i < count; i++) {
			x[i] = points[2 * i];
			y[i] = points[2 * i + 1];
		}
		return through(x, y, count > 2 && x[0] == x[count - 1] && y[0] == y[count - 1]);
	}

	private static HudPath through(float[] x, float[] y, boolean closed) {
		int count = x.length;
		float[] nx = new float[count];
		float[] ny = new float[count];
		for (int i = 0; i < count; i++) {
			int before = i > 0 ? i - 1 : closed ? count - 2 : -1;
			int after = i < count - 1 ? i + 1 : closed ? 1 : -1;
			float ax = before < 0 ? 0 : side(x[before], y[before], x[i], y[i], true);
			float ay = before < 0 ? 0 : side(x[before], y[before], x[i], y[i], false);
			float bx = after < 0 ? ax : side(x[i], y[i], x[after], y[after], true);
			float by = after < 0 ? ay : side(x[i], y[i], x[after], y[after], false);
			if (before < 0) {
				ax = bx;
				ay = by;
			}
			float mx = ax + bx;
			float my = ay + by;
			float length = (float) Math.sqrt(mx * mx + my * my);
			if (length < 1e-4F) {
				nx[i] = ax;
				ny[i] = ay;
				continue;
			}
			mx /= length;
			my /= length;
			float miter = Math.min(MAX_MITER, 1 / Math.max(0.1F, mx * ax + my * ay));
			nx[i] = mx * miter;
			ny[i] = my * miter;
		}
		return new HudPath(x, y, nx, ny, closed);
	}

	private static float side(float x0, float y0, float x1, float y1, boolean horizontal) {
		float dx = x1 - x0;
		float dy = y1 - y0;
		float length = Math.max(1e-4F, (float) Math.sqrt(dx * dx + dy * dy));
		return horizontal ? -dy / length : dx / length;
	}
}
