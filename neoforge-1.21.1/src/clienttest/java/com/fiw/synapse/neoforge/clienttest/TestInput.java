package com.fiw.synapse.neoforge.clienttest;

import java.lang.reflect.Method;

import org.lwjgl.glfw.GLFW;

import net.minecraft.client.KeyboardHandler;
import net.minecraft.client.MouseHandler;

/**
 * Mouse and keys, fed into the same private methods the GLFW callbacks call, so hit tests,
 * focus, NeoForge input events and key bindings all behave as for a player. Coordinates are
 * GUI (scaled) pixels. Reflection is fine here: the dev client runs with Mojang's own names.
 */
final class TestInput {
	static final int LEFT = 0;
	static final int RIGHT = 1;
	private static final int PRESS = 1;
	private static final int RELEASE = 0;
	/** Longer than the 250 ms window in which two clicks count as a double click. */
	private static final int CLICK_GAP_TICKS = 6;

	private final TestClient test;

	TestInput(TestClient test) {
		this.test = test;
	}

	void move(double x, double y) {
		test.client(() -> {
			var window = test.minecraft.getWindow();
			double rawX = x * window.getScreenWidth() / window.getGuiScaledWidth();
			double rawY = y * window.getScreenHeight() / window.getGuiScaledHeight();
			// The first move after startup is only remembered, so send it twice.
			for (int i = 0; i < 2; i++) {
				call(MouseHandler.class, test.minecraft.mouseHandler, "onMove",
						new Class<?>[] { long.class, double.class, double.class }, window.getWindow(), rawX, rawY);
			}
		});
	}

	/** Press and release at the current mouse position. */
	void click(int button) {
		button(button, PRESS);
		test.waitTicks(2);
		button(button, RELEASE);
		test.waitTicks(CLICK_GAP_TICKS);
	}

	void clickAt(double x, double y) {
		move(x, y);
		test.waitTicks(1);
		click(LEFT);
	}

	private void button(int button, int action) {
		test.client(() -> call(MouseHandler.class, test.minecraft.mouseHandler, "onPress",
				new Class<?>[] { long.class, int.class, int.class, int.class },
				test.minecraft.getWindow().getWindow(), button, action, 0));
	}

	/** One key, pressed and released. Takes a GLFW key code. */
	void key(int key) {
		hold(key, true);
		hold(key, false);
	}

	/** Presses a key and keeps it down, or lets it go. */
	void hold(int key, boolean down) {
		test.client(() -> call(KeyboardHandler.class, test.minecraft.keyboardHandler, "keyPress",
				new Class<?>[] { long.class, int.class, int.class, int.class, int.class },
				test.minecraft.getWindow().getWindow(), key, 0, down ? PRESS : RELEASE, 0));
		test.waitTicks(1);
	}

	/** Presses a mouse button and keeps it down, or lets it go. */
	void holdButton(int button, boolean down) {
		button(button, down ? PRESS : RELEASE);
		test.waitTicks(1);
	}

	/**
	 * Characters as the keyboard layout would produce them. Before them comes the
	 * inventory key without its letter: it closes a container screen, but not while a field is in use.
	 */
	void type(String text) {
		var screen = test.client(() -> test.minecraft.screen);
		key(GLFW.GLFW_KEY_E);
		test.check(test.client(() -> test.minecraft.screen == screen), "the inventory key closed the screen while typing");
		text.codePoints().forEach(codepoint -> test.client(() -> call(KeyboardHandler.class,
				test.minecraft.keyboardHandler, "charTyped", new Class<?>[] { long.class, int.class, int.class },
				test.minecraft.getWindow().getWindow(), codepoint, 0)));
		test.waitTicks(1);
	}

	private static void call(Class<?> owner, Object target, String name, Class<?>[] types, Object... args) {
		try {
			Method method = owner.getDeclaredMethod(name, types);
			method.setAccessible(true);
			method.invoke(target, args);
		} catch (ReflectiveOperationException e) {
			throw new IllegalStateException("input method " + name, e);
		}
	}
}
