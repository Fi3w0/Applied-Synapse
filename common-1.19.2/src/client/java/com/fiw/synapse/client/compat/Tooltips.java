package com.fiw.synapse.client.compat;

import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

import com.mojang.blaze3d.vertex.PoseStack;

import org.jetbrains.annotations.Nullable;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.util.FormattedCharSequence;

/**
 * Tooltips drawn after the whole screen, over everything on it. Later versions do this themselves; 1.19.2 draws
 * a button's tooltip in the middle of the screen, where labels then cover it.
 */
public final class Tooltips {
	private static final Map<AbstractWidget, Tooltip> OF_WIDGETS = new WeakHashMap<>();
	@Nullable
	private static List<FormattedCharSequence> next;

	/** Gives a widget its tooltip, or takes it away. */
	public static void set(AbstractWidget widget, @Nullable Tooltip tooltip) {
		if (tooltip == null) {
			OF_WIDGETS.remove(widget);
		} else {
			OF_WIDGETS.put(widget, tooltip);
		}
	}

	/** Shows these lines at the mouse once the screen is drawn. */
	public static void afterScreen(List<FormattedCharSequence> lines) {
		next = lines;
	}

	/** Shows a widget's tooltip, if it has one, at the mouse once the screen is drawn. */
	public static void afterScreen(AbstractWidget widget) {
		Tooltip tooltip = OF_WIDGETS.get(widget);
		if (tooltip != null) {
			next = tooltip.lines();
		}
	}

	/** Called by the loader once a screen is drawn. */
	public static void render(Screen screen, PoseStack pose, int mouseX, int mouseY) {
		List<FormattedCharSequence> lines = next;
		next = null;
		if (!OF_WIDGETS.isEmpty()) {
			for (var child : screen.children()) {
				if (child instanceof AbstractWidget widget && shows(widget, mouseX, mouseY)
						&& OF_WIDGETS.get(widget) != null) {
					lines = OF_WIDGETS.get(widget).lines();
				}
			}
		}
		if (lines != null) {
			Font font = Minecraft.getInstance().font;
			int width = lines.stream().mapToInt(font::width).max().orElse(0);
			screen.renderTooltip(pose, lines, inside(screen, width, mouseX), mouseY);
		}
	}

	/**
	 * Where to put the mouse for a tooltip this wide. With no room at its right, the game goes to the left of it, in
	 * a small window past the edge; later versions stop there.
	 */
	static int inside(Screen screen, int width, int mouseX) {
		return mouseX + 12 + width > screen.width ? Math.max(mouseX, width + 20) : mouseX;
	}

	/** Under the mouse, or reached with the keyboard. A button that is off explains itself too. */
	private static boolean shows(AbstractWidget widget, int mouseX, int mouseY) {
		return widget.visible && (mouseX >= widget.x && mouseY >= widget.y && mouseX < widget.x + widget.getWidth()
				&& mouseY < widget.y + widget.getHeight()
				|| widget.isFocused() && LastInput.isKeyboard());
	}

	private Tooltips() {
	}
}
