package com.fiw.synapse.client.holo;

import java.util.Arrays;

import com.fiw.synapse.holo.HoloTerminalBlockEntity;

/**
 * Precomputed static local-space quad geometry and lookup tables for the ME Holo Terminal.
 * Built once at class load so each frame only transforms cached vertices and moving parts.
 */
final class HoloGeometry {
	static final float TAU = (float) (Math.PI * 2);
	static final float CORE_Y = .65f;
	static final int PARTICLES = 22;
	static final int PENTAGON = 5;

	static final float[] PARTICLE_OFFSET = new float[PARTICLES];
	static final float[] PARTICLE_PHASE = new float[PARTICLES];
	static final float[] PARTICLE_Z = new float[PARTICLES];
	static final float[] PENT_COS = new float[PENTAGON];
	static final float[] PENT_SIN = new float[PENTAGON];
	static final float[] ORBIT_COS = new float[HoloTerminalBlockEntity.PREVIEW_SLOTS];
	static final float[] ORBIT_SIN = new float[HoloTerminalBlockEntity.PREVIEW_SLOTS];

	static final Lod NEAR = build(false);
	static final Lod FAR = build(true);
	static final float[] LOCK_BRIGHT = buildLockBright();
	static final float[] LOCK_DARK = buildLockDark();

	/** Flat xyz triples (12 floats per quad) grouped by how they are tinted. */
	record Lod(float[] rays, float[] bright, float[] tint) {
	}

	static {
		for (int i = 0; i < PARTICLES; i++) {
			PARTICLE_OFFSET[i] = i * .618f;
			PARTICLE_PHASE[i] = i * 4.1f;
			PARTICLE_Z[i] = (float) Math.sin(i * 4.1) * .1f;
		}
		for (int i = 0; i < PENTAGON; i++) {
			double a = TAU * i / PENTAGON;
			PENT_COS[i] = (float) Math.cos(a);
			PENT_SIN[i] = (float) Math.sin(a);
		}
		int slots = HoloTerminalBlockEntity.PREVIEW_SLOTS;
		for (int i = 0; i < slots; i++) {
			double a = TAU * i / slots;
			ORBIT_COS[i] = (float) Math.cos(a);
			ORBIT_SIN[i] = (float) Math.sin(a);
		}
	}

	private HoloGeometry() {
	}

	private static Lod build(boolean far) {
		Quads rays = new Quads();
		Quads bright = new Quads();
		Quads tint = new Quads();

		int rayCount = far ? 6 : 16;
		for (int i = 0; i < rayCount; i++) {
			float a = TAU * i / rayCount;
			float b = TAU * (i + 1) / rayCount;
			float ca = cos(a), sa = sin(a), cb = cos(b), sb = sin(b);
			rays.quad(
					.09f * ca, 0, .09f * sa,
					.09f * cb, 0, .09f * sb,
					.32f * cb, .48f, .13f * sb,
					.32f * ca, .48f, .13f * sa);
		}

		ring(bright, 0, .055f, 0, .135f, .009f, far ? 12 : 32);
		ring(tint, 0, .105f, 0, .17f, .005f, far ? 12 : 32);

		int n = far ? 32 : 72;
		for (int i = 0; i < n; i++) {
			float a = TAU * i / n, b = TAU * (i + 1) / n;
			float ca = cos(a), sa = sin(a), cb = cos(b), sb = sin(b);
			line(tint, .316f * ca, CORE_Y + .285f * sa, .14f * sa,
					.316f * cb, CORE_Y + .285f * sb, .14f * sb, .004f);
			if (Math.abs(sa) < .72f) {
				line(bright, .446f * ca, CORE_Y + .446f * sa, 0,
						.446f * cb, CORE_Y + .446f * sb, 0, .005f);
				if (!far) {
					float r = i % 3 == 0 ? .408f : .426f;
					line(tint, r * ca, CORE_Y + r * sa, 0,
							.44f * ca, CORE_Y + .44f * sa, 0, .004f);
				}
			}
		}

		return new Lod(rays.toArray(), bright.toArray(), tint.toArray());
	}

	private static float[] buildLockBright() {
		Quads q = new Quads();
		float z = .18f;
		q.rect(-.125f, .53f, .125f, .69f, z);
		q.rect(-.088f, .69f, -.056f, .773f, z);
		q.rect(.056f, .69f, .088f, .773f, z);
		q.rect(-.069f, .773f, .069f, .805f, z);
		return q.toArray();
	}

	private static float[] buildLockDark() {
		Quads q = new Quads();
		float z = .18f;
		q.rect(-.026f, .6f, .026f, .648f, z);
		q.rect(-.012f, .566f, .012f, .61f, z);
		return q.toArray();
	}

	private static void ring(Quads q, float x, float y, float z, float r, float w, int n) {
		for (int i = 0; i < n; i++) {
			float a = TAU * i / n, b = TAU * (i + 1) / n;
			float ca = cos(a), sa = sin(a), cb = cos(b), sb = sin(b);
			q.quad(
					x + r * ca, y - .18f * r * sa, z + r * sa,
					x + r * cb, y - .18f * r * sb, z + r * sb,
					x + r * cb, y + w - .18f * r * sb, z + r * sb,
					x + r * ca, y + w - .18f * r * sa, z + r * sa);
		}
	}

	private static void line(Quads q, float x, float y, float z, float u, float v, float depth, float w) {
		float du = u - x, dv = v - y;
		float len = (float) Math.sqrt(du * du + dv * dv);
		float dx = len > 0 ? dv * (w / len) : 0;
		float dy = len > 0 ? du * (w / len) : w;
		q.quad(
				x - dx, y + dy, z,
				x + dx, y - dy, z,
				u + dx, v - dy, depth,
				u - dx, v + dy, depth);
	}

	private static float sin(double angle) {
		return (float) Math.sin(angle);
	}

	private static float cos(double angle) {
		return (float) Math.cos(angle);
	}

	private static final class Quads {
		private float[] data = new float[256];
		private int len;

		void rect(float x, float y, float right, float top, float z) {
			quad(x, y, z, right, y, z, right, top, z, x, top, z);
		}

		void quad(float x0, float y0, float z0, float x1, float y1, float z1,
				float x2, float y2, float z2, float x3, float y3, float z3) {
			if (len + 12 > data.length) {
				data = Arrays.copyOf(data, data.length * 2);
			}
			data[len++] = x0;
			data[len++] = y0;
			data[len++] = z0;
			data[len++] = x1;
			data[len++] = y1;
			data[len++] = z1;
			data[len++] = x2;
			data[len++] = y2;
			data[len++] = z2;
			data[len++] = x3;
			data[len++] = y3;
			data[len++] = z3;
		}

		float[] toArray() {
			return Arrays.copyOf(data, len);
		}
	}
}
