package com.fiw.synapse.core.p2p;

import java.util.Locale;
import java.util.Optional;

/** Hex parsing, formatting and 4-color nibble helpers for AE2 16-bit P2P frequencies. */
public final class P2PFrequency {
	public static final short UNBOUND = 0;

	private P2PFrequency() {
	}

	/** Formats a 16-bit frequency as 4 uppercase hex digits, or {@code ----} when unbound. */
	public static String format(short frequency) {
		if (frequency == UNBOUND) {
			return "----";
		}
		return String.format(Locale.ROOT, "%04X", Short.toUnsignedInt(frequency));
	}

	/**
	 * Parses a 1 to 4 digit hex string (optional {@code 0x} or {@code #} prefix). Returns empty
	 * for blank or invalid input. {@code 0} / {@code 0000} parses as {@link #UNBOUND}.
	 */
	public static Optional<Short> parse(String raw) {
		if (raw == null) {
			return Optional.empty();
		}
		String s = raw.trim();
		if (s.startsWith("#")) {
			s = s.substring(1);
		} else if (s.startsWith("0x") || s.startsWith("0X")) {
			s = s.substring(2);
		}
		if (s.isEmpty() || s.length() > 4) {
			return Optional.empty();
		}
		for (int i = 0; i < s.length(); i++) {
			char c = s.charAt(i);
			boolean hex = (c >= '0' && c <= '9') || (c >= 'a' && c <= 'f') || (c >= 'A' && c <= 'F');
			if (!hex) {
				return Optional.empty();
			}
		}
		int parsed = Integer.parseInt(s, 16);
		return Optional.of((short) (parsed & 0xFFFF));
	}

	/** Returns the 4-bit color nibble (0 to 15) at position {@code slot} (0 = most significant). */
	public static int nibble(short frequency, int slot) {
		if (slot < 0 || slot > 3) {
			throw new IllegalArgumentException("slot must be 0..3: " + slot);
		}
		return (Short.toUnsignedInt(frequency) >> (4 * (3 - slot))) & 0xF;
	}
}
