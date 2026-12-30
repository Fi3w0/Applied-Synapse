package com.fiw.synapse.client.ae;

import net.minecraft.client.gui.Font;

import appeng.client.gui.style.ScreenStyle;
import appeng.client.gui.widgets.AETextField;

/** EditBox no longer has a filter. Check both typing and pasting before replacing a selection. */
class NumericTextField extends AETextField {
	NumericTextField(ScreenStyle style, Font font) {
		super(style, font, 0, 0, 0, 0);
	}

	@Override
	public void insertText(String text) {
		if (TypedNumber.accepts(text)) {
			super.insertText(text);
		}
	}

	@Override
	public void setValue(String value) {
		if (TypedNumber.accepts(value)) {
			super.setValue(value);
		}
	}
}
