package com.fiw.synapse.neoforge.clienttest.looks;

/** One mockup: its size in GUI pixels and how to draw it with its top-left corner at (x, y). */
public interface MockPainter {
	String name();

	/** False while the files it draws from have not been generated. */
	default boolean ready() {
		return true;
	}

	int width();

	int height();

	void paint(MockKit k, int x, int y);
}
