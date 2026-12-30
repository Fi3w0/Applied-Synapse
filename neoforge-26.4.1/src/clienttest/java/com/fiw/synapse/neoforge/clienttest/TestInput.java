package com.fiw.synapse.neoforge.clienttest;

import org.lwjgl.sdl.SDLKeyboard;

import com.mojang.blaze3d.platform.InputConstants;

import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonInfo;

/**
 * Mouse and keys, fed into the same callbacks the SDL window calls, so hit tests,
 * focus, NeoForge input events and key bindings all behave as for a player. Coordinates are
 * GUI (scaled) pixels.
 */
final class TestInput {
	static final int LEFT = InputConstants.MOUSE_BUTTON_LEFT;
	static final int RIGHT = InputConstants.MOUSE_BUTTON_RIGHT;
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
				test.minecraft.mouseHandler.onMove(window.handle(), rawX, rawY, 0, 0);
			}
		});
	}

	/** Press and release at the current mouse position. */
	void click(int button) {
		button(button, InputConstants.PRESS);
		test.waitTicks(2);
		button(button, InputConstants.RELEASE);
		test.waitTicks(CLICK_GAP_TICKS);
	}

	void clickAt(double x, double y) {
		move(x, y);
		test.waitTicks(1);
		click(LEFT);
	}

	private void button(int button, int action) {
		test.client(() -> test.minecraft.mouseHandler.onButton(test.minecraft.getWindow().handle(),
				new MouseButtonInfo(button, 0), action));
	}

	/** One key, pressed and released. Takes an {@link InputConstants} key scancode. */
	void key(int key) {
		hold(key, true);
		hold(key, false);
	}

	/** Presses a key and keeps it down, or lets it go. */
	void hold(int key, boolean down) {
		test.client(() -> test.minecraft.keyboardHandler.keyPress(test.minecraft.getWindow().handle(),
				down ? InputConstants.PRESS : InputConstants.RELEASE, new KeyEvent(key, keycode(key), 0, false)));
		test.waitTicks(1);
	}

	/** Presses a mouse button and keeps it down, or lets it go. */
	void holdButton(int button, boolean down) {
		button(button, down ? InputConstants.PRESS : InputConstants.RELEASE);
		test.waitTicks(1);
	}

	/**
	 * Characters as the keyboard layout would produce them. Before them comes the
	 * inventory key without its letter: it closes a container screen, but not while a field is in use.
	 */
	void type(String text) {
		var screen = test.client(() -> test.minecraft.gui.screen());
		key(InputConstants.KEY_E);
		test.check(test.client(() -> test.minecraft.gui.screen() == screen),
				"the inventory key closed the screen while typing");
		text.codePoints().forEach(codepoint -> test.client(() -> test.minecraft.keyboardHandler.charTyped(
				test.minecraft.getWindow().handle(), new CharacterEvent(codepoint))));
		test.waitTicks(1);
	}

	private static int keycode(int key) {
		return switch (key) {
			case InputConstants.KEY_BACKSPACE -> InputConstants.KEYCODE_BACKSPACE;
			case InputConstants.KEY_END -> InputConstants.KEYCODE_END;
			case InputConstants.KEY_RETURN -> InputConstants.KEYCODE_RETURN;
			case InputConstants.KEY_TAB -> InputConstants.KEYCODE_TAB;
			default -> SDLKeyboard.SDL_GetKeyFromScancode(key, (short) 0, false);
		};
	}
}
