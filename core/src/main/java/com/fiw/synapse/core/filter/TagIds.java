package com.fiw.synapse.core.filter;

import java.util.Locale;

/** Small helpers for the ids written in rules. */
public final class TagIds {
	private TagIds() {
	}

	/** Adds {@code minecraft:} when the id has no namespace. */
	public static String withNamespace(String id) {
		return id.indexOf(':') < 0 ? "minecraft:" + id : id;
	}

	/** Trims, lowercases and drops a leading {@code #} or {@code @} (how JEI and EMI write tags and mods). */
	public static String clean(String text) {
		String trimmed = text.trim().toLowerCase(Locale.ROOT);
		return trimmed.startsWith("#") || trimmed.startsWith("@") ? trimmed.substring(1).trim() : trimmed;
	}

	/** Validates a full {@code namespace:path} id and throws with a position on bad syntax. */
	public static String validateId(String raw, int offset, boolean allowWildcard) throws RuleSyntaxException {
		String id = withNamespace(raw);
		int colon = id.indexOf(':');
		if (id.indexOf(':', colon + 1) >= 0) {
			throw new RuleSyntaxException(RuleSyntaxException.Reason.TWO_COLONS, offset);
		}
		if (colon == 0) {
			throw new RuleSyntaxException(RuleSyntaxException.Reason.NAMESPACE_EMPTY, offset);
		}
		if (colon == id.length() - 1) {
			throw new RuleSyntaxException(RuleSyntaxException.Reason.PATH_EMPTY, offset + raw.length());
		}
		if (id.startsWith("..:")) {
			// The one namespace of allowed characters that Minecraft refuses, by throwing.
			throw RuleSyntaxException.unexpected('.', offset);
		}
		for (int i = 0; i < colon; i++) {
			char c = id.charAt(i);
			if (!isNamespaceChar(c, allowWildcard)) {
				throw RuleSyntaxException.unexpected(c, offset + i);
			}
		}
		for (int i = colon + 1; i < id.length(); i++) {
			char c = id.charAt(i);
			if (!isPathChar(c, allowWildcard)) {
				throw RuleSyntaxException.unexpected(c, offset + i);
			}
		}
		return id;
	}

	/** Validates a mod id (namespace characters only, no {@code :} or {@code /}). */
	public static void validateModId(String modId) throws RuleSyntaxException {
		if (modId.contains(":")) {
			throw new RuleSyntaxException(RuleSyntaxException.Reason.COLON_IN_MOD, modId.indexOf(':'));
		}
		for (int i = 0; i < modId.length(); i++) {
			char c = modId.charAt(i);
			if (!isNamespaceChar(c, false)) {
				throw RuleSyntaxException.unexpected(c, i);
			}
		}
	}

	public static boolean isNamespaceChar(char c, boolean allowWildcard) {
		return c >= 'a' && c <= 'z' || c >= '0' && c <= '9' || c == '_' || c == '-' || c == '.'
				|| (allowWildcard && c == '*');
	}

	public static boolean isPathChar(char c, boolean allowWildcard) {
		return isNamespaceChar(c, allowWildcard) || c == '/';
	}
}
