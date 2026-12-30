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
		return MathExpressionParser.parse(expandUnits(text), format).map(value -> UnitAmount.stored(value, unit))
				.orElseGet(OptionalLong::empty);
	}

	/** AE2 19 parses arithmetic without suffixes. Keep the multiplier attached to its operand. */
	private static String expandUnits(String text) {
		var output = new StringBuilder();
		for (int i = 0; i < text.length(); i++) {
			char next = text.charAt(i);
			int power = "kmgt".indexOf(Character.toLowerCase(next)) + 1;
			if (power == 0) {
				output.append(next);
				continue;
			}
			// The typed operand itself: a suffix before this one already became a closing parenthesis.
			if (i == 0 || "0123456789.)".indexOf(text.charAt(i - 1)) < 0) {
				return text; // AE2's own reader refuses a suffix that was not expanded.
			}
			int start = output.length();
			if (start > 0 && output.charAt(start - 1) == ')') {
				int depth = 1;
				for (start--; start > 0 && depth > 0;) {
					char c = output.charAt(--start);
					depth += c == '(' ? -1 : c == ')' ? 1 : 0;
				}
			} else {
				while (start > 0 && "0123456789.".indexOf(output.charAt(start - 1)) >= 0) {
					start--;
				}
			}
			boolean binary = i + 1 < text.length() && Character.toLowerCase(text.charAt(i + 1)) == 'i';
			if (binary) {
				i++;
			}
			long multiplier = binary ? 1L << (10 * power) : (long) Math.pow(1000, power);
			output.insert(start, '(').append('*').append(multiplier).append(')');
		}
		return output.toString();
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
		return OptionalLong.of(com.fiw.synapse.Numbers.clamp(value, Integer.MIN_VALUE, Integer.MAX_VALUE));
	}

	/** Like {@link #parse}, with anything above {@code max} read as {@code max}. */
	public static OptionalLong parseUpTo(String text, long max) {
		OptionalLong value = parse(text);
		return value.isPresent() ? OptionalLong.of(Math.min(max, value.getAsLong())) : value;
	}
}
