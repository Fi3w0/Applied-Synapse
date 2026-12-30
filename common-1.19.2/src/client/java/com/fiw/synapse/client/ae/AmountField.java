package com.fiw.synapse.client.ae;

import java.util.OptionalLong;
import java.util.function.IntConsumer;

import com.fiw.synapse.client.TypedText;

import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.Component;

import appeng.client.gui.style.PaletteColor;
import appeng.client.gui.style.ScreenStyle;
import appeng.client.gui.widgets.AETextField;

/**
 * AE2's text field for a whole number. A typed number is applied when the field is left or
 * Enter is pressed, never per key: the "5" on the way to "5000" must not act on the stock.
 * Sums such as 64*20 or 5k work, as in AE2's own number fields.
 */
public final class AmountField extends AETextField {
	private static final int MAX = 9_999_999;

	private final int normal;
	private final int wrong;
	private final IntConsumer apply;
	/** The server value last shown, to tell an edit from a sync. */
	private int shown;
	private boolean edited;
	private boolean emptyWhenZero;
	private boolean signed;
	/** The number is taken, but does not do what it says. */
	private boolean doubtful;
	private boolean red;
	/** The window is being resized: losing the focus is not the player leaving the field. */
	private boolean held;

	public AmountField(ScreenStyle style, Font font, Component narration, IntConsumer apply) {
		super(style, font, 0, 0, 0, 0);
		this.apply = apply;
		setMessage(narration);
		setBordered(false);
		setMaxLength(16);
		setFilter(TypedNumber::accepts);
		normal = style.getColor(PaletteColor.TEXTFIELD_TEXT).toARGB();
		wrong = style.getColor(PaletteColor.TEXTFIELD_ERROR).toARGB();
		setResponder(text -> {
			edited = true;
			dye();
		});
	}

	private void dye() {
		String text = getValue();
		red = !text.isEmpty() && parsed(text).isEmpty() || doubtful && !edited;
		setTextColor(red ? wrong : normal);
	}

	public boolean isRed() {
		return red;
	}

	/** Red for the number the server has; the tooltip should say why. A number being typed is not judged yet. */
	public void doubt(boolean doubtful) {
		this.doubtful = doubtful;
		dye();
	}

	/** Zero shows as an empty field with this text in it. */
	public AmountField emptyWhenZero(Component placeholder) {
		emptyWhenZero = true;
		setPlaceholder(placeholder);
		return this;
	}

	/** Also takes numbers below zero, as a priority can be. */
	public AmountField signed() {
		signed = true;
		return this;
	}

	private OptionalLong parsed(String text) {
		return signed ? TypedNumber.parseSigned(text) : TypedNumber.parseUpTo(text, MAX);
	}

	/** Shows the server value unless the player is typing. */
	public void sync(int value) {
		if (!isFocused() && (value != shown || edited)) {
			show(value);
		}
	}

	public void show(int value) {
		shown = value;
		TypedText.show(this, value == 0 && emptyWhenZero ? "" : Integer.toString(value));
		moveCursorToEnd();
		edited = false;
	}

	public void commit() {
		String text = getValue();
		var typed = text.isEmpty() && emptyWhenZero ? OptionalLong.of(0) : parsed(text);
		if (!edited || typed.isEmpty()) {
			return;
		}
		int value = (int) typed.getAsLong();
		boolean changed = value != shown;
		// Shows the result of a sum.
		show(value);
		if (changed) {
			apply.accept(value);
		}
	}

	void hold(boolean held) {
		this.held = held;
	}

	@Override
	public void setFocused(boolean focused) {
		if (isFocused() && !focused && !held) {
			commit();
		}
		super.setFocused(focused);
	}

	/** The tab key takes the focus away without a word to setFocused. */
	@Override
	protected void onFocusedChanged(boolean focused) {
		if (!focused && !held) {
			commit();
		}
		super.onFocusedChanged(focused);
	}
}
