package com.fiw.synapse.core.admin;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Reads one flat JSON object whose values are all {@code true} or {@code false}, and nothing
 * else. Strict on purpose: anything it cannot read throws with the character position.
 */
final class FlatJsonReader {
	private final String text;
	private int pos;

	FlatJsonReader(String text) {
		// Windows editors may start a UTF-8 file with a byte order mark.
		this.text = text.startsWith("\uFEFF") ? text.substring(1) : text;
	}

	Map<String, Boolean> read() {
		Map<String, Boolean> out = new LinkedHashMap<>();
		expect('{');
		if (!accept('}')) {
			do {
				String key = string();
				expect(':');
				boolean value = bool();
				if (out.putIfAbsent(key, value) != null) {
					throw error("\"" + key + "\" appears twice");
				}
			} while (accept(','));
			expect('}');
		}
		skipSpace();
		if (pos < text.length()) {
			throw error("text after the closing '}'");
		}
		return out;
	}

	private String string() {
		expect('"');
		int start = pos;
		while (pos < text.length() && text.charAt(pos) != '"') {
			char c = text.charAt(pos);
			if (c == '\\' || c < ' ') {
				throw error("unexpected character in a key");
			}
			pos++;
		}
		if (pos >= text.length()) {
			throw error("a key is not closed");
		}
		return text.substring(start, pos++);
	}

	private boolean bool() {
		skipSpace();
		for (String word : new String[] {"true", "false"}) {
			if (text.startsWith(word, pos)) {
				int end = pos + word.length();
				if (end == text.length() || !Character.isLetterOrDigit(text.charAt(end))) {
					pos = end;
					return word.equals("true");
				}
			}
		}
		throw error("expected true or false");
	}

	private void expect(char c) {
		if (!accept(c)) {
			throw error("expected '" + c + "'");
		}
	}

	private boolean accept(char c) {
		skipSpace();
		if (pos < text.length() && text.charAt(pos) == c) {
			pos++;
			return true;
		}
		return false;
	}

	private void skipSpace() {
		while (pos < text.length() && Character.isWhitespace(text.charAt(pos))) {
			pos++;
		}
	}

	private IllegalArgumentException error(String message) {
		return new IllegalArgumentException(message + " at character " + pos);
	}
}
