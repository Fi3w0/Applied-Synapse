package com.fiw.synapse.clienttest;

/** A point on the screen, with the few methods the checks need. */
final class Vector2f {
	float x;
	float y;

	Vector2f(float x, float y) {
		this.x = x;
		this.y = y;
	}

	Vector2f(Vector2f other) {
		this(other.x, other.y);
	}

	Vector2f sub(Vector2f other) {
		x -= other.x;
		y -= other.y;
		return this;
	}

	Vector2f normalize() {
		float length = length();
		x /= length;
		y /= length;
		return this;
	}

	float dot(Vector2f other) {
		return x * other.x + y * other.y;
	}

	float distance(Vector2f other) {
		return new Vector2f(this).sub(other).length();
	}

	private float length() {
		return (float) Math.sqrt(x * x + y * y);
	}

	void max(Vector2f other) {
		x = Math.max(x, other.x);
		y = Math.max(y, other.y);
	}

	void min(Vector2f other) {
		x = Math.min(x, other.x);
		y = Math.min(y, other.y);
	}
}
