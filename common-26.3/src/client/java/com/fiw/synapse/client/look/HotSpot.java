package com.fiw.synapse.client.look;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.input.InputWithModifiers;
import net.minecraft.network.chat.Component;

/**
 * A button whose shape is already painted on the screen: it adds the click, the keyboard
 * focus, the narration and whatever its painter draws (the label, a hover wash).
 */
public final class HotSpot extends AbstractButton {
	/** Draws the button in screen coordinates; {@code lit} while hovered or focused and usable. */
	public interface Painter {
		void paint(GuiGraphicsExtractor g, HotSpot spot, boolean lit);
	}

	private final Runnable press;
	private final Painter painter;

	public HotSpot(int x, int y, int width, int height, Component label, Runnable press, Painter painter) {
		super(x, y, width, height, label);
		this.press = press;
		this.painter = painter;
	}

	@Override
	public void onPress(InputWithModifiers input) {
		press.run();
	}

	@Override
	protected void extractContents(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a) {
		// A mouse click also focuses the button; only keyboard focus should keep it lit.
		boolean focused = isFocused() && Minecraft.getInstance().getLastInputType().isKeyboard();
		painter.paint(graphics, this, active && (isHovered() || focused));
	}

	/** Washes the button's area. */
	public void wash(GuiGraphicsExtractor graphics) {
		graphics.fill(getX(), getY(), getRight(), getBottom(), Look.HOVER);
	}

	@Override
	protected void updateWidgetNarration(NarrationElementOutput output) {
		defaultButtonNarrationText(output);
	}
}
