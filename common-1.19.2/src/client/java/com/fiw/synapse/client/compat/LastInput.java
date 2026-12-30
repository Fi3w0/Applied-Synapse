package com.fiw.synapse.client.compat;

/** Whether the player last used the keyboard or the mouse in a screen. The loader reports both. */
public final class LastInput {
	private static boolean keyboard;

	public static void keyboard(boolean used) {
		keyboard = used;
	}

	public static boolean isKeyboard() {
		return keyboard;
	}

	private LastInput() {
	}
}
