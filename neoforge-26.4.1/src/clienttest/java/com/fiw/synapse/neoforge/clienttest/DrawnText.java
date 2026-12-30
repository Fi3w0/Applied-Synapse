package com.fiw.synapse.neoforge.clienttest;

import java.lang.reflect.Field;

import net.minecraft.client.gui.Font;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.client.renderer.state.gui.GuiTextRenderState;

/** The layout checks need the original text and coordinates, private since 26.2. */
final class DrawnText {
	private DrawnText() {
	}

	private static Field field(String name) {
		try {
			Field field = GuiTextRenderState.class.getDeclaredField(name);
			field.setAccessible(true);
			return field;
		} catch (ReflectiveOperationException e) {
			throw new AssertionError(e);
		}
	}

	private static final Field X = field("x");

	static int x(GuiTextRenderState state) {
		try {
			return (int) X.get(state);
		} catch (IllegalAccessException e) {
			throw new AssertionError(e);
		}
	}

	private static final Field Y = field("y");

	static int y(GuiTextRenderState state) {
		try {
			return (int) Y.get(state);
		} catch (IllegalAccessException e) {
			throw new AssertionError(e);
		}
	}

	private static final Field COLOR = field("color");

	static int color(GuiTextRenderState state) {
		try {
			return (int) COLOR.get(state);
		} catch (IllegalAccessException e) {
			throw new AssertionError(e);
		}
	}

	private static final Field FONT = field("font");

	static Font font(GuiTextRenderState state) {
		try {
			return (Font) FONT.get(state);
		} catch (IllegalAccessException e) {
			throw new AssertionError(e);
		}
	}

	private static final Field TEXT = field("text");

	static FormattedCharSequence text(GuiTextRenderState state) {
		try {
			return (FormattedCharSequence) TEXT.get(state);
		} catch (IllegalAccessException e) {
			throw new AssertionError(e);
		}
	}
}
