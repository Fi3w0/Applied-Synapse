package com.fiw.synapse.client.compat;

import org.jetbrains.annotations.Nullable;

import com.mojang.blaze3d.vertex.PoseStack;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.network.chat.Component;

/** A text field with a word in it that says what goes there, while it is empty and not being typed in. */
public final class HintBox extends EditBox {
	private final Font font;
	private boolean framed = true;
	@Nullable
	private Component hint;

	public HintBox(Font font, int x, int y, int width, int height, Component name) {
		super(font, x, y, width, height, name);
		this.font = font;
	}

	public void setHint(Component hint) {
		this.hint = hint;
	}

	@Override
	public void setBordered(boolean bordered) {
		super.setBordered(bordered);
		framed = bordered;
	}

	@Override
	public void renderButton(PoseStack poses, int mouseX, int mouseY, float partial) {
		super.renderButton(poses, mouseX, mouseY, partial);
		if (hint != null && isVisible() && getValue().isEmpty() && !isFocused()) {
			font.drawShadow(poses, hint, framed ? x + 4 : x, framed ? y + (height - 8) / 2F : y, DEFAULT_TEXT_COLOR);
		}
	}
}
