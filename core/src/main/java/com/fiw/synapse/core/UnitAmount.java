package com.fiw.synapse.core;

import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;
import java.util.OptionalLong;

/**
 * Amounts as AE2's number fields show them: a fluid is stored by the millibucket but read and typed in
 * buckets. {@code unit} is how much of the stored amount makes one, 1 for items.
 */
public final class UnitAmount {
	private static final BigDecimal MAX = BigDecimal.valueOf(Long.MAX_VALUE);

	private UnitAmount() {
	}

	/**
	 * 1500 with a unit of 1000 is "1.5". The shortest number that {@link #stored} reads as this amount: on Fabric
	 * a bucket has 81000 units, and one of them is a number without end.
	 */
	public static String show(long stored, int unit) {
		if (unit <= 1 || stored < 0) {
			return unit <= 1 ? Long.toString(stored) : "-" + show(-stored, unit);
		}
		BigDecimal amount = BigDecimal.valueOf(stored);
		BigDecimal size = BigDecimal.valueOf(unit);
		for (int digits = 0;; digits++) {
			BigDecimal shown = amount.divide(size, digits, RoundingMode.DOWN);
			if (shown.multiply(size).setScale(0, RoundingMode.UP).compareTo(amount) == 0) {
				return shown.toPlainString();
			}
		}
	}

	/**
	 * The stored amount for a typed number, or nothing for one below zero, too large, or a part of an
	 * item. Less than the smallest stored amount rounds up, as in AE2.
	 */
	public static OptionalLong stored(BigDecimal typed, int unit) {
		if (typed.signum() < 0 || unit <= 1 && typed.stripTrailingZeros().scale() > 0) {
			return OptionalLong.empty();
		}
		BigDecimal stored = typed.multiply(BigDecimal.valueOf(Math.max(1, unit)), MathContext.DECIMAL128)
				.setScale(0, RoundingMode.UP);
		return stored.compareTo(MAX) > 0 ? OptionalLong.empty() : OptionalLong.of(stored.longValueExact());
	}
}
