package com.fiw.synapse.client;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.network.chat.Component;

/** Text buttons as AE2 15 has them, which is vanilla's look, for the screens that are not built on AE2's screen system. */
public final class Ae2Buttons {
	private Ae2Buttons() {
	}

	public static Button create(int x, int y, int width, int height, Component label, Button.OnPress press) {
		return new Fitted(x, y, width, height, label, press);
	}

	public static Button create(int x, int y, int width, int height, Component label, Button.OnPress press,
			Tooltip tooltip) {
		Button button = create(x, y, width, height, label, press);
		button.setTooltip(tooltip);
		return button;
	}

	/** Vanilla scrolls a long label; this shrinks or cuts it like every other text of the mod. */
	private static final class Fitted extends Button {
		Fitted(int x, int y, int width, int height, Component label, OnPress press) {
			super(x, y, width, height, label, press, DEFAULT_NARRATION);
		}

		@Override
		public void renderString(GuiGraphics graphics, Font font, int color) {
			TextFit.box(graphics, font, getMessage(), getX() + 2, getY() + (getHeight() - 9) / 2 + 1,
					getWidth() - 4, 8, color, TextFit.Align.CENTER);
		}
	}
}
