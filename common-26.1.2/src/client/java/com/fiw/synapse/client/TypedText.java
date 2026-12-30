package com.fiw.synapse.client;

import java.util.List;

import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;

/**
 * Keeps what the player typed when the window or the GUI scale changes: the game then builds
 * all widgets again, empty. Without this a rename saved after that would erase the name.
 */
public final class TypedText {
	private TypedText() {
	}

	/** Runs the rebuild and puts the text and the focus back, field by field in the same order. */
	public static void keep(Screen screen, Runnable rebuild) {
		List<EditBox> before = fields(screen);
		List<String> texts = before.stream().map(EditBox::getValue).toList();
		int focused = screen.getFocused() instanceof EditBox box ? before.indexOf(box) : -1;
		int cursor = focused < 0 ? 0 : before.get(focused).getCursorPosition();
		rebuild.run();
		List<EditBox> after = fields(screen);
		for (int i = 0; i < Math.min(texts.size(), after.size()); i++) {
			if (!after.get(i).getValue().equals(texts.get(i))) {
				show(after.get(i), texts.get(i));
			}
		}
		if (focused >= 0 && focused < after.size()) {
			screen.setFocused(after.get(focused));
			after.get(focused).setCursorPosition(cursor);
			after.get(focused).setHighlightPos(cursor);
		}
	}

	private static List<EditBox> fields(Screen screen) {
		return screen.children().stream().filter(EditBox.class::isInstance).map(EditBox.class::cast).toList();
	}

	/**
	 * Shows a saved value from its start; a plain setValue shows the end of a long one, and
	 * keeps the scroll of a longer text before it: 5000 after 4*1k+1000 showed as 000.
	 */
	public static void show(EditBox field, String value) {
		field.setValue(value);
		field.moveCursorToStart(false);
	}
}
