package com.fiw.synapse.client.look;

import com.fiw.synapse.client.compat.LastInput;
import com.mojang.blaze3d.vertex.PoseStack;
import com.fiw.synapse.client.compat.GuiGraphics;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.network.chat.Component;

/**
 * A button whose shape is already painted on the screen: it adds the click, the keyboard
 * focus, the narration and whatever its painter draws (the label, a hover wash).
 */
public final class HotSpot extends AbstractButton {
	/** Draws the button in screen coordinates; {@code lit} while hovered or focused and usable. */
	public interface Painter {
		void paint(GuiGraphics g, HotSpot spot, boolean lit);
	}

	private final Runnable press;
	private final Painter painter;

	public HotSpot(int x, int y, int width, int height, Component label, Runnable press, Painter painter) {
		super(x, y, width, height, label);
		this.press = press;
		this.painter = painter;
	}

	@Override
	public void onPress() {
		press.run();
	}

	@Override
	public void renderButton(PoseStack poses, int mouseX, int mouseY, float a) {
		GuiGraphics graphics = new GuiGraphics(poses);
		// A mouse click also focuses the button; only keyboard focus should keep it lit.
		boolean focused = isFocused() && LastInput.isKeyboard();
		painter.paint(graphics, this, active && (isHovered || focused));
	}

	/** Washes the button's area. */
	public void wash(GuiGraphics graphics) {
		graphics.fill(x, y, x + getWidth(), y + getHeight(), Look.HOVER);
	}

	@Override
	public void updateNarration(NarrationElementOutput output) {
		defaultButtonNarrationText(output);
	}
}
