package com.fiw.synapse.neoforge.clienttest;

import java.util.ArrayList;
import java.util.List;

import org.joml.Vector2f;

import appeng.client.gui.widgets.AETextField;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;

/**
 * Reads what the open container screen draws, without looking at pixels: no two texts run
 * into each other, no text runs over the edge of a button or field, no two widgets overlap
 * and no text leaves the window; {@link OwnLabels} adds cut labels and raw lang keys, {@link HoverChecks}
 * the tooltips. {@link TestClient#screenshot} runs it on every picture.
 */
final class LayoutChecks {
	/** A line of text is 8 px high; lines closer than 9 px touch each other's descenders. */
	private static final int LINE = 9;
	/** The largest amounts most fields take. The bounds of an Analog Level Emitter are longer and scroll. */
	private static final String NUMBER = "[0-9]{1,7}";
	/** Rounding of shrunk text. */
	private static final float SLACK = 0.6F;

	record Box(String what, float left, float top, float right, float bottom) {
		boolean touches(Box other) {
			return Math.min(right, other.right) - Math.max(left, other.left) > SLACK
					&& Math.min(bottom, other.bottom) - Math.max(top, other.top) > SLACK;
		}

		/** The same words in the same place: a glow drawn around a text, or AE2 drawing its field twice. */
		boolean same(Box other) {
			return what.equals(other.what) && Math.abs(left - other.left) <= 2 && Math.abs(top - other.top) <= 2;
		}

		/** Without the free line below the letters. */
		Box glyphs() {
			return new Box(what, left, top, right, bottom - 1);
		}

		boolean inside(Box other) {
			return left >= other.left - 1 && right <= other.right + 1 && top >= other.top - 1
					&& bottom <= other.bottom + 1;
		}

		@Override
		public String toString() {
			return "\"" + what + "\" (" + Math.round(left) + "," + Math.round(top) + " to " + Math.round(right) + ","
					+ Math.round(bottom) + ")";
		}
	}

	/** The faults of the open container screen, or of the HUD in the world; none when another kind of screen is open. */
	static List<String> faults(TestClient test) {
		return test.client(() -> {
			if (test.minecraft.screen instanceof AbstractContainerScreen<?> screen) {
				return faults(test, screen);
			}
			return test.minecraft.screen == null && test.minecraft.player != null ? HudChecks.faults(test) : List.<String>of();
		});
	}

	private static List<String> faults(TestClient test, AbstractContainerScreen<?> screen) {
		var state = new RecordingGraphics(test.minecraft);
		// Drawing at a different mouse position would close the inventory's hover-only ring slot.
		var gameWindow = test.minecraft.getWindow();
		int x = (int) (test.minecraft.mouseHandler.xpos() * gameWindow.getGuiScaledWidth() / gameWindow.getScreenWidth());
		int y = (int) (test.minecraft.mouseHandler.ypos() * gameWindow.getGuiScaledHeight() / gameWindow.getScreenHeight());
		screen.renderWithTooltip(state, x, y, 0);

		List<Box> texts = texts(state);
		List<String> faults = new ArrayList<>();
		List<Box> widgets = new ArrayList<>();
		for (var child : screen.children()) {
			if (child instanceof AbstractWidget widget && widget.visible) {
				widgets.add(new Box(widget.getClass().getSimpleName() + " " + widget.getMessage().getString(),
						widget.getX(), widget.getY(), widget.getRight(), widget.getBottom()));
				if (child instanceof EditBox field && field.getValue().matches(NUMBER)
						&& test.minecraft.font.width(field.getValue()) > field.getInnerWidth()) {
					faults.add("the field with " + field.getValue() + " is too narrow for it");
				}
				// "12345" of 123456789012 reads as another number: the tooltip has to have the whole.
				if (child instanceof AETextField field && test.minecraft.font.width(field.getValue()) > field.getInnerWidth()
						&& field.getTooltipMessage().stream()
								.noneMatch(line -> line.getString().contains(field.getValue()))) {
					faults.add("the field with " + field.getValue() + " cuts it and has no tooltip with all of it");
				}
			}
		}

		faults.addAll(slotFaults(screen, texts, widgets));

		Box panel = new Box("panel", screen.getGuiLeft(), screen.getGuiTop(),
				screen.getGuiLeft() + screen.getXSize(), screen.getGuiTop() + screen.getYSize());
		Box window = new Box("window", 0, 0, screen.width, screen.height);
		for (int i = 0; i < texts.size(); i++) {
			Box text = texts.get(i);
			String label = OwnLabels.fault(text.what());
			if (label != null) {
				faults.add(text + " " + label);
			}
			if (!text.inside(window)) {
				faults.add(text + " leaves the window");
			}
			// AE2's own Spanish priority screen does this; ours must not.
			if (screen.getClass().getName().startsWith("com.fiw.synapse.") && text.left() >= panel.left()
					&& text.left() < panel.right() && text.right() > panel.right() + 1) {
				faults.add(text + " runs out of the panel, which ends at " + Math.round(panel.right()));
			}
			for (Box other : texts.subList(i + 1, texts.size())) {
				if (text.touches(other) && !text.same(other)) {
					faults.add(text + " runs into " + other);
				}
			}
			for (Box widget : widgets) {
				if (text.glyphs().touches(widget) && !text.inside(widget)) {
					faults.add(text + " crosses the edge of " + widget);
				}
			}
		}
		for (int i = 0; i < widgets.size(); i++) {
			for (Box other : widgets.subList(i + 1, widgets.size())) {
				// A small button lying on a larger one is meant.
				if (widgets.get(i).touches(other) && !widgets.get(i).inside(other) && !other.inside(widgets.get(i))) {
					faults.add(widgets.get(i) + " overlaps " + other);
				}
			}
		}
		var ringSlots = screen.getMenu().slots.stream()
				.filter(com.fiw.synapse.ring.RingEquipSlot::is)
				.map(slot -> java.util.Map.entry(slot, slot.isActive()))
				.toList();
		faults.addAll(HoverChecks.faults(test, screen));
		// Restore hover-sensitive ring slot visibility after HoverChecks sweeps an imagined mouse.
		ringSlots.forEach(entry -> com.fiw.synapse.ring.RingEquipSlot.show(entry.getKey(), entry.getValue()));
		return faults;
	}

	/** Slots keep clear of each other, of the widgets, and of every text but their own amount. */
	private static List<String> slotFaults(AbstractContainerScreen<?> screen, List<Box> texts, List<Box> widgets) {
		List<String> faults = new ArrayList<>();
		List<Box> slots = new ArrayList<>();
		for (var slot : screen.getMenu().slots) {
			if (slot.isActive()) {
				int x = screen.getGuiLeft() + slot.x;
				int y = screen.getGuiTop() + slot.y;
				// The creative inventory parks the slots it does not show far outside the window.
				if (x > -16 && y > -16) {
					slots.add(new Box("slot " + slot.index, x, y, x + 16, y + 16));
				}
			}
		}
		for (int i = 0; i < slots.size(); i++) {
			Box slot = slots.get(i);
			Box roomy = new Box("", slot.left() - 1, slot.top() - 1, slot.right() + 1, slot.bottom() + 1);
			slots.subList(i + 1, slots.size()).stream().filter(slot::touches)
					.forEach(other -> faults.add(slot + " overlaps " + other));
			widgets.stream().filter(slot::touches).forEach(widget -> faults.add(slot + " lies under " + widget));
			texts.stream().filter(text -> text.glyphs().touches(slot) && !text.glyphs().inside(roomy))
					.forEach(text -> faults.add(text + " runs over " + slot));
		}
		return faults;
	}

	/** Whether all of this text can be read on the open screen or in the tooltip under the mouse, on one line or more. */
	static boolean uncut(TestClient test, String text) {
		var state = new RecordingGraphics(test.minecraft);
		var window = test.minecraft.getWindow();
		int x = (int) test.minecraft.mouseHandler.xpos() * window.getGuiScaledWidth() / window.getScreenWidth();
		int y = (int) test.minecraft.mouseHandler.ypos() * window.getGuiScaledHeight() / window.getScreenHeight();
		var graphics = state;
		test.minecraft.screen.renderWithTooltip(graphics, x, y, 0);
		graphics.includeTooltips();
		// Lines do not come in reading order, so the text is put together from the pieces that go on with it.
		List<String> pieces = texts(state).stream().map(box -> box.what().replaceAll("\\s", ""))
				.filter(piece -> !piece.isEmpty()).toList();
		return madeOf(text.replaceAll("\\s", ""), pieces);
	}

	/** A cut text and its tooltip start alike, so every piece that fits next is tried. */
	private static boolean madeOf(String text, List<String> pieces) {
		return text.isEmpty() || pieces.stream().filter(text::startsWith).distinct()
				.anyMatch(piece -> madeOf(text.substring(piece.length()), pieces));
	}

	/** The colour a line of the open screen is drawn in. */
	static int color(TestClient test, String line) {
		var state = new RecordingGraphics(test.minecraft);
		test.minecraft.screen.renderWithTooltip(state, 1, 1, 0);
		List<Integer> found = new ArrayList<>();
		state.texts.forEach(text -> {
			Box box = box(text);
			if (box != null && box.what().equals(line)) {
				found.add(text.color);
			}
		});
		if (found.isEmpty()) {
			throw new AssertionError("no line \"" + line + "\" on the screen");
		}
		return found.getFirst();
	}

	/** Every readable text of a drawn screen, in the order it was drawn. */
	static List<Box> texts(RecordingGraphics state) {
		List<Box> texts = new ArrayList<>();
		state.texts.forEach(text -> {
			Box box = box(text);
			if (box != null) {
				texts.add(box);
			}
		});
		return texts;
	}

	/** Where a straight text is drawn, cut to its clip area; null when nothing of it shows. */
	private static Box box(RecordingGraphics.Text text) {
		if (text.color >>> 24 < 0x80) {
			// The glow around a readout, not a text.
			return null;
		}
		String string = letters(text);
		if (string.isBlank()) {
			return null;
		}
		Vector2f from = text.pose.transformPosition(text.x, text.y, new Vector2f());
		Vector2f to = text.pose.transformPosition(text.x + text.font.width(text.text), text.y + LINE, new Vector2f());
		var clip = text.scissor;
		if (clip != null) {
			from.max(new Vector2f(clip.left(), clip.top()));
			to.min(new Vector2f(clip.right(), clip.bottom()));
		}
		return to.x <= from.x || to.y <= from.y ? null : new Box(string, from.x, from.y, to.x, to.y);
	}

	static String letters(RecordingGraphics.Text text) {
		StringBuilder string = new StringBuilder();
		text.text.accept((index, style, codepoint) -> {
			string.appendCodePoint(codepoint);
			return true;
		});
		return string.toString();
	}

	private LayoutChecks() {
	}
}
