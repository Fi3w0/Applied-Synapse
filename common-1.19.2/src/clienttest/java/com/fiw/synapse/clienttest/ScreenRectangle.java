package com.fiw.synapse.clienttest;

/** A box on the screen. */
record ScreenRectangle(int left, int top, int width, int height) {
	int right() {
		return left + width;
	}

	int bottom() {
		return top + height;
	}
}
