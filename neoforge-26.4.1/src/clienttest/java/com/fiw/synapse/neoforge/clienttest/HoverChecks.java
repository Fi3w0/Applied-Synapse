package com.fiw.synapse.neoforge.clienttest;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import com.fiw.synapse.AppliedSynapse;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.renderer.state.gui.BlitRenderState;
import net.minecraft.client.renderer.state.gui.GuiRenderState;
import net.minecraft.core.registries.BuiltInRegistries;

import appeng.client.gui.widgets.IconButton;

/**
 * Moves an imagined mouse over the whole open screen and reads every tooltip that comes up: it
 * stays in the window, shows no raw lang key and no cut label of ours, and does not say its
 * heading twice. A button with only an icon must have one, and must look off when it is off.
 */
final class HoverChecks {
	/** Half a slot, so nothing a player can aim at is missed. */
	private static final int STEP = 9;
	/** Toolbars and card slots stand beside the panel. */
	private static final int MARGIN = 24;
	/** Shorter headings turn up inside other lines by chance. */
	private static final int MIN_HEADING = 4;
	/** Where Minecraft puts a tooltip's first line, in pixels above the mouse. */
	private static final int ABOVE_MOUSE = 12;

	/** Runs on the client thread. */
	static Set<String> faults(TestClient test, AbstractContainerScreen<?> screen) {
		Set<String> faults = new LinkedHashSet<>();
		int right = Math.min(screen.width, screen.getLeftPos() + screen.getImageWidth() + MARGIN);
		int bottom = Math.min(screen.height, screen.getTopPos() + screen.getImageHeight());
		for (int y = Math.max(0, screen.getTopPos()); y < bottom; y += STEP) {
			for (int x = Math.max(0, screen.getLeftPos() - MARGIN); x < right; x += STEP) {
				read(screen, tooltip(test, screen, x, y), x, y, faults);
			}
		}
		for (var child : screen.children()) {
			if (child instanceof IconButton button && button.isVisible()) {
				String name = "the button " + button.getClass().getSimpleName() + " at " + button.getX() + ","
						+ button.getY();
				if (tooltip(test, screen, button.getX() + button.getWidth() / 2,
						button.getY() + button.getHeight() / 2).isEmpty()) {
					faults.add(name + " has an icon and no tooltip");
				}
				if (!button.active && !faded(test, screen, button)) {
					faults.add(name + " (" + button.getMessage().getString() + ") is off but looks usable");
				}
			}
		}
		return faults;
	}

	private static void read(AbstractContainerScreen<?> screen, List<LayoutChecks.Box> lines, int mouseX, int mouseY,
			Set<String> faults) {
		boolean tooTall = tooTallForeignItem(screen, lines, mouseX, mouseY);
		for (int i = 0; i < lines.size(); i++) {
			var line = lines.get(i);
			String label = OwnLabels.fault(line.what());
			if (label != null) {
				faults.add("tooltip line " + line.what() + " " + label);
			}
			// Minecraft starts every tooltip above the mouse, so near the window's top it is cut there.
			boolean pushedOut = line.top() < 0 && lines.getFirst().top() < mouseY - ABOVE_MOUSE;
			if (!tooTall && (line.left() < 0 || pushedOut || line.right() > screen.width
					|| line.bottom() > screen.height + 1)) {
				faults.add("tooltip line " + line + " leaves the window");
			}
			String heading = lines.getFirst().what();
			if (i > 0 && heading.length() >= MIN_HEADING && line.what().startsWith(heading)) {
				faults.add("tooltip says its heading twice: " + line.what());
			}
		}
	}

	/**
	 * An item of another mod in a slot, whose own tooltip is taller than any window of this size: AE2's
	 * Acceleration Card lists every machine that takes it, and add-ons bring many.
	 */
	private static boolean tooTallForeignItem(AbstractContainerScreen<?> screen, List<LayoutChecks.Box> lines, int mouseX,
			int mouseY) {
		double top = lines.stream().mapToDouble(LayoutChecks.Box::top).min().orElse(0);
		double bottom = lines.stream().mapToDouble(LayoutChecks.Box::bottom).max().orElse(0);
		int x = mouseX - screen.getLeftPos();
		int y = mouseY - screen.getTopPos();
		return bottom - top > screen.height - 2 * ABOVE_MOUSE && screen.getMenu().slots.stream()
				.anyMatch(slot -> slot.isActive() && slot.hasItem() && x >= slot.x - 1 && x < slot.x + 17 && y >= slot.y - 1
						&& y < slot.y + 17 && !BuiltInRegistries.ITEM.getKey(slot.getItem().getItem()).getNamespace()
								.equals(AppliedSynapse.MOD_ID));
	}

	/** The tooltip at a spot given from the panel's corner, in one line. */
	static String at(TestClient test, int x, int y) {
		return test.client(() -> {
			var screen = (AbstractContainerScreen<?>) test.minecraft.gui.screen();
			return String.join(" ", tooltip(test, screen, screen.getLeftPos() + x, screen.getTopPos() + y).stream()
					.sorted(Comparator.comparingDouble(LayoutChecks.Box::top)).map(LayoutChecks.Box::what).toList());
		});
	}

	/** The lines of the tooltip a mouse at this spot brings up; empty without one. */
	private static List<LayoutChecks.Box> tooltip(TestClient test, AbstractContainerScreen<?> screen, int x, int y) {
		var window = test.minecraft.getWindow();
		double savedX = test.minecraft.mouseHandler.getScaledXPos(window);
		double savedY = test.minecraft.mouseHandler.getScaledYPos(window);
		moveMouse(test, x, y);
		try {
			var state = new GuiRenderState();
			var graphics = new GuiGraphicsExtractor(test.minecraft, state, x, y);
			screen.extractRenderState(graphics);
			int before = LayoutChecks.texts(state).size();
			graphics.extractDeferredElements();
			List<LayoutChecks.Box> all = LayoutChecks.texts(state);
			return new ArrayList<>(all.subList(before, all.size()));
		} finally {
			moveMouse(test, savedX, savedY);
		}
	}

	private static void moveMouse(TestClient test, double x, double y) {
		var window = test.minecraft.getWindow();
		double rawX = x * window.getScreenWidth() / window.getGuiScaledWidth();
		double rawY = y * window.getScreenHeight() / window.getGuiScaledHeight();
		test.minecraft.mouseHandler.onMove(window.handle(), rawX, rawY, 0, 0);
	}

	/** Whether something inside the button is drawn see-through, as AE2 does with small buttons that are off. */
	private static boolean faded(TestClient test, AbstractContainerScreen<?> screen, IconButton button) {
		var state = new GuiRenderState();
		screen.extractRenderState(new GuiGraphicsExtractor(test.minecraft, state, 1, 1));
		boolean[] found = { false };
		state.forEachElement(element -> {
			if (element instanceof BlitRenderState blit && blit.bounds() != null && blit.color() >>> 24 < 0xC0
					&& blit.bounds().left() >= button.getX() - 1 && blit.bounds().right() <= button.getRight() + 1
					&& blit.bounds().top() >= button.getY() - 1 && blit.bounds().bottom() <= button.getBottom() + 4) {
				found[0] = true;
			}
		}, GuiRenderState.TraverseRange.ALL);
		return found[0];
	}

	private HoverChecks() {
	}
}
