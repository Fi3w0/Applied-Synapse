package com.fiw.synapse.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;

import net.minecraft.client.Minecraft;
import com.fiw.synapse.client.compat.Tooltips;
import com.fiw.synapse.client.compat.GuiGraphics;
import com.fiw.synapse.client.compat.Tooltip;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.components.Button;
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
		Tooltips.set(button, tooltip);
		return button;
	}

	/** A label that does not fit shrinks or is cut like every other text of the mod; the game would run it over the edge. */
	private static final class Fitted extends Button {
		private static final int SHEET_WIDTH = 200;
		private static final int SHEET_HEIGHT = 20;

		Fitted(int x, int y, int width, int height, Component label, OnPress press) {
			super(x, y, width, height, label, press);
		}

		@Override
		public void renderButton(PoseStack poses, int mouseX, int mouseY, float partial) {
			GuiGraphics graphics = new GuiGraphics(poses);
			RenderSystem.enableBlend();
			RenderSystem.defaultBlendFunc();
			RenderSystem.enableDepthTest();
			RenderSystem.setShaderColor(1, 1, 1, alpha);
			face(graphics, 46 + getYImage(isHoveredOrFocused()) * SHEET_HEIGHT);
			RenderSystem.setShaderColor(1, 1, 1, 1);
			TextFit.box(graphics, Minecraft.getInstance().font, getMessage(), x + 2, y + (height - 9) / 2 + 1, width - 4, 8,
					(active ? 0xFFFFFF : 0xA0A0A0) | Math.round(alpha * 255) << 24, TextFit.Align.CENTER);
		}

		/** The four corners of the game's button picture, so one lower than 20 pixels keeps its lower edge. */
		private void face(GuiGraphics graphics, int v) {
			int left = width / 2;
			int right = width - left;
			int top = Math.min(height, SHEET_HEIGHT) / 2;
			int bottom = Math.min(height, SHEET_HEIGHT) - top;
			graphics.blit(WIDGETS_LOCATION, x, y, 0, v, left, top);
			graphics.blit(WIDGETS_LOCATION, x + left, y, SHEET_WIDTH - right, v, right, top);
			graphics.blit(WIDGETS_LOCATION, x, y + top, 0, v + SHEET_HEIGHT - bottom, left, bottom);
			graphics.blit(WIDGETS_LOCATION, x + left, y + top, SHEET_WIDTH - right, v + SHEET_HEIGHT - bottom, right, bottom);
		}
	}
}
