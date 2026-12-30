package com.fiw.synapse.client;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.network.chat.Component;

import appeng.client.gui.widgets.AE2Button;

/** Text buttons with AE2's own look, for the screens that are not built on AE2's screen system. */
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

	/** AE2 scrolls a long label; this shrinks or cuts it like every other text of the mod. */
	private static final class Fitted extends AE2Button {
		Fitted(int x, int y, int width, int height, Component label, OnPress press) {
			super(x, y, width, height, label, press);
		}

		@Override
		protected void renderButtonText(GuiGraphicsExtractor graphics, Font font, int padding, int color,
				int yOffset) {
			TextFit.box(graphics, font, getMessage(), getX() + padding, getY() + (getHeight() - 9) / 2 + 1 - yOffset,
					getWidth() - 2 * padding, 8, color, TextFit.Align.CENTER);
		}
	}
}
