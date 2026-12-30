package com.fiw.synapse.client.compat;

import java.nio.FloatBuffer;

import com.mojang.math.Matrix4f;

/**
 * A matrix's numbers by column and row ({@code m30} is the shift along x), as later versions name them.
 * The game's own matrix keeps them to itself here. Render thread only: one object is reused.
 */
public final class MatrixValues {
	private static final MatrixValues SHARED = new MatrixValues();

	private final FloatBuffer values = FloatBuffer.allocate(16);

	public static MatrixValues of(Matrix4f matrix) {
		matrix.store(SHARED.values);
		return SHARED;
	}

	private MatrixValues() {
	}

	public float m00() {
		return values.get(0);
	}

	public float m01() {
		return values.get(1);
	}

	public float m02() {
		return values.get(2);
	}

	public float m10() {
		return values.get(4);
	}

	public float m11() {
		return values.get(5);
	}

	public float m12() {
		return values.get(6);
	}

	public float m20() {
		return values.get(8);
	}

	public float m21() {
		return values.get(9);
	}

	public float m22() {
		return values.get(10);
	}

	public float m30() {
		return values.get(12);
	}

	public float m31() {
		return values.get(13);
	}

	public float m32() {
		return values.get(14);
	}
}
