package com.fiw.synapse.client.look;

/** Row geometry and scrolling for a fixed-height list. */
public final class ScrollList {
	public final int x;
	public final int y;
	public final int width;
	public final int rows;
	public final int rowHeight;
	private int offset;

	public ScrollList(int x, int y, int width, int rows, int rowHeight) {
		this.x = x;
		this.y = y;
		this.width = width;
		this.rows = rows;
		this.rowHeight = rowHeight;
	}

	public int height() {
		return rows * rowHeight;
	}

	public int offset() {
		return offset;
	}

	public void scroll(double amount, int size) {
		offset = com.fiw.synapse.Numbers.clamp(offset - (int) Math.signum(amount), 0, Math.max(0, size - rows));
	}

	public void clampTo(int size) {
		offset = com.fiw.synapse.Numbers.clamp(offset, 0, Math.max(0, size - rows));
	}

	public boolean contains(double mx, double my) {
		return mx >= x && mx < x + width && my >= y && my < y + height();
	}

	/** The list index under the mouse, or -1. */
	public int indexAt(double mx, double my, int size) {
		if (!contains(mx, my)) {
			return -1;
		}
		int index = offset + (int) ((my - y) / rowHeight);
		return index < size ? index : -1;
	}

	public int rowY(int index) {
		return y + (index - offset) * rowHeight;
	}

	public boolean visible(int index) {
		return index >= offset && index < offset + rows;
	}
}
