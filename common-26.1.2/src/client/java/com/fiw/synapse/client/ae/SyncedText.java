package com.fiw.synapse.client.ae;

import com.fiw.synapse.client.TypedText;
import com.fiw.synapse.core.UnitAmount;

import appeng.client.gui.widgets.AETextField;

/** A text field that follows a value of the server until the player types something else in it. */
public final class SyncedText {
	private final AETextField field;
	private String shown = "";

	public SyncedText(AETextField field) {
		this.field = field;
	}

	/** Another row was chosen: its value replaces whatever is in the field. */
	public void show(String value) {
		shown = value;
		TypedText.show(field, value);
	}

	/** Follows a change made elsewhere, and the player's own once it is saved. */
	public void sync(String value) {
		sync(value, field.getValue().equals(value));
	}

	/** The same for a stored amount shown in units of this size; a typed sum of the same worth is saved too. */
	public void sync(long stored, int unit) {
		var typed = TypedNumber.parse(field.getValue(), unit);
		sync(UnitAmount.show(stored, unit), typed.isPresent() && typed.getAsLong() == stored);
	}

	private void sync(String value, boolean saved) {
		if (!value.equals(shown) && (saved || field.getValue().equals(shown))) {
			show(value);
		}
	}
}
