package com.fiw.synapse.client.compat;

import java.util.List;

import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

/** The text a button or field shows under the mouse. See {@link Tooltips}. */
public record Tooltip(Component text) {
	private static final int WIDTH = 170;

	public static Tooltip create(Component text) {
		return new Tooltip(text);
	}

	List<FormattedCharSequence> lines() {
		return Minecraft.getInstance().font.split(text, WIDTH);
	}
}
