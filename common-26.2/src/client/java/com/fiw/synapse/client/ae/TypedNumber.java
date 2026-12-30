package com.fiw.synapse.client.ae;

import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.Locale;
import java.util.OptionalLong;

import com.fiw.synapse.core.UnitAmount;

import appeng.client.gui.MathExpressionParser;

/** Whole numbers as AE2's own number fields read them: {@code 64*20}, {@code 5k} and so on. */
public final class TypedNumber {
	private static final String SIGNS = "0123456789+-*/^(). kKmMgGtTi";

	private TypedNumber() {
	}

	/** True while the text could still become a number, for the filter of a text field. */
	public static boolean accepts(String text) {
		return text.chars().allMatch(c -> SIGNS.indexOf(c) >= 0);
	}

	/** The value from 0 up, or nothing while the text is not a whole number. */
	public static OptionalLong parse(String text) {
		return parse(text, 1);
	}

	/** The stored amount for a number typed in units of this size: 1.5 buckets are 1500. */
	public static OptionalLong parse(String text, int unit) {
		if (text.isBlank()) {
			return OptionalLong.empty();
		}
		// Always a point, whatever the computer's language: the fields take no comma.
		DecimalFormat format = new DecimalFormat("#.######", DecimalFormatSymbols.getInstance(Locale.ROOT));
		format.setParseBigDecimal(true);
		return MathExpressionParser.parse(text, format).map(value -> UnitAmount.stored(value, unit))
				.orElseGet(OptionalLong::empty);
	}

	/** A whole number that may be below zero, such as a priority, cut to what an int holds. */
	public static OptionalLong parseSigned(String text) {
		if (text.isBlank()) {
			return OptionalLong.empty();
		}
		String typed = text.strip();
		boolean negative = typed.startsWith("-");
		OptionalLong size = parse(negative ? typed.substring(1) : typed);
		if (size.isEmpty()) {
			return size;
		}
		long value = negative ? -size.getAsLong() : size.getAsLong();
		return OptionalLong.of(Math.clamp(value, Integer.MIN_VALUE, Integer.MAX_VALUE));
	}

	/** Like {@link #parse}, with anything above {@code max} read as {@code max}. */
	public static OptionalLong parseUpTo(String text, long max) {
		OptionalLong value = parse(text);
		return value.isPresent() ? OptionalLong.of(Math.min(max, value.getAsLong())) : value;
	}
}
