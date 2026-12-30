package com.fiw.synapse.neoforge.clienttest;

import java.util.List;

import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.world.inventory.Slot;

/** Layout checks on the open screen, run on the client thread. */
final class ScreenChecks {
	/**
	 * Every visible widget lies inside the game window (GUI pixels), the panel fits the window,
	 * and every active slot is on screen (AE2 puts upgrade slots beside the panel).
	 */
	static void insideWindow(TestClient test) {
		insideWindow(test, true);
	}

	/** Like {@link #insideWindow}, but the panel's frame may be cut by the window's edge. */
	static void contentInWindow(TestClient test) {
		insideWindow(test, false);
	}

	private static void insideWindow(TestClient test, boolean panel) {
		String outside = test.client(() -> {
			var screen = test.minecraft.gui.screen();
			StringBuilder found = new StringBuilder();
			for (var child : screen.children()) {
				if (child instanceof AbstractWidget widget && widget.isVisible()
						&& (widget.getX() < 0 || widget.getY() < 0 || widget.getRight() > screen.width
								|| widget.getBottom() > screen.height)) {
					found.append(widget.getClass().getSimpleName()).append(" at ").append(widget.getX()).append(',')
							.append(widget.getY()).append("; ");
				}
			}
			if (screen instanceof AbstractContainerScreen<?> container) {
				if (panel && (container.getLeftPos() < 0 || container.getTopPos() < 0)) {
					found.append("the panel (").append(container.getImageWidth()).append('x')
							.append(container.getImageHeight()).append(") is larger than the window; ");
				}
				for (Slot slot : container.getMenu().slots) {
					int x = container.getLeftPos() + slot.x;
					int y = container.getTopPos() + slot.y;
					if (slot.isActive() && (x < 0 || y < 0 || x + 16 > screen.width || y + 16 > screen.height)) {
						found.append("slot ").append(slot.index).append(" outside the window; ");
					}
				}
			}
			return found.toString();
		});
		test.check(outside.isEmpty(), "widgets outside the window: " + outside);
	}

	static List<EditBox> fields(TestClient test) {
		return test.minecraft.gui.screen().children().stream().filter(EditBox.class::isInstance).map(EditBox.class::cast)
				.toList();
	}

	/** The middle of a button, found by its translation key (or literal text). */
	static void press(TestClient test, String label) {
		String shown = net.minecraft.client.resources.language.I18n.get(label);
		int[] at = test.client(() -> test.minecraft.gui.screen().children().stream()
				.filter(child -> child instanceof AbstractWidget && !(child instanceof EditBox))
				.map(AbstractWidget.class::cast)
				.filter(widget -> widget.isVisible() && widget.active && widget.getMessage().getString().equals(shown))
				.map(widget -> new int[] { widget.getX() + widget.getWidth() / 2,
						widget.getY() + widget.getHeight() / 2 })
				.findFirst().orElseThrow(() -> new AssertionError("no active button " + shown)));
		test.input.clickAt(at[0], at[1]);
	}

	/** Whether the button with this translation key can be pressed. */
	static boolean active(TestClient test, String label) {
		String shown = net.minecraft.client.resources.language.I18n.get(label);
		return test.client(() -> test.minecraft.gui.screen().children().stream()
				.anyMatch(child -> child instanceof AbstractWidget widget && widget.isVisible() && widget.active
						&& widget.getMessage().getString().equals(shown)));
	}

	/** Uses what is under the crosshair and waits for its screen, settled. */
	static void openByUse(TestClient test, Class<? extends net.minecraft.client.gui.screens.Screen> screen) {
		test.waitTicks(10);
		test.input.click(TestInput.RIGHT);
		test.waitClient(screen.getSimpleName(), () -> screen.isInstance(test.minecraft.gui.screen()));
		test.waitTicks(10);
	}

	/** A picture of the open screen with the pointer out of the way. */
	static void shoot(TestClient test, String name) {
		test.input.move(1, 1);
		test.screenshot(name);
		insideWindow(test);
	}

	static void close(TestClient test) {
		test.input.key(com.mojang.blaze3d.platform.InputConstants.KEY_ESCAPE);
		test.waitClient("the screen to close", () -> test.minecraft.gui.screen() == null);
	}

	/** Clicks a spot given relative to the panel's top left corner. */
	static void clickPanel(TestClient test, int x, int y) {
		int[] at = test.client(() -> {
			var screen = (AbstractContainerScreen<?>) test.minecraft.gui.screen();
			return new int[] { screen.getLeftPos() + x, screen.getTopPos() + y };
		});
		test.input.clickAt(at[0], at[1]);
	}

	private ScreenChecks() {
	}

	/** Whether a field shows its text from the first letter; the game keeps the scroll to itself. */
	static boolean fromStart(EditBox field) {
		try {
			var scroll = EditBox.class.getDeclaredField("displayPos");
			scroll.setAccessible(true);
			return scroll.getInt(field) == 0;
		} catch (ReflectiveOperationException e) {
			throw new AssertionError(e);
		}
	}
}
