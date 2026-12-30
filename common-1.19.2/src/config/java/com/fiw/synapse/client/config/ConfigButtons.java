package com.fiw.synapse.client.config;

import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;

/** The game's plain button in its usual size. */
final class ConfigButtons {
	private static final int WIDTH = 150;
	private static final int HEIGHT = 20;

	static Button of(Component label, Button.OnPress press) {
		return new Button(0, 0, WIDTH, HEIGHT, label, press);
	}

	private ConfigButtons() {
	}
}
