package com.fiw.synapse.client.compat;

import org.jetbrains.annotations.Nullable;

import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.events.GuiEventListener;

/** Lets text fields know that the focus moved: here a screen only remembers which one has it. */
public final class Focus {
	/** Call it before the screen takes {@code next}. */
	public static void move(@Nullable GuiEventListener before, @Nullable GuiEventListener next) {
		if (before != next && before instanceof EditBox left && left.isFocused()) {
			left.setFocus(false);
		}
		if (next instanceof EditBox entered && !entered.isFocused()) {
			entered.setFocus(true);
		}
	}

	private Focus() {
	}
}
