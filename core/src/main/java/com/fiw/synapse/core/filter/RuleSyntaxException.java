package com.fiw.synapse.core.filter;

/**
 * A rule text that cannot be read. {@link #position()} is the character it failed at. The screens
 * say why in the player's language, by the id of the {@link Reason}.
 */
public final class RuleSyntaxException extends Exception {
	public enum Reason {
		EMPTY("empty"),
		TAG_MISSING("tag_missing"),
		PARENTHESIS_MISSING("parenthesis_missing"),
		TOO_LONG("too_long"),
		UNEXPECTED("unexpected"),
		TWO_COLONS("two_colons"),
		NAMESPACE_EMPTY("namespace_empty"),
		PATH_EMPTY("path_empty"),
		COLON_IN_MOD("colon_in_mod");

		private final String id;

		Reason(String id) {
			this.id = id;
		}

		public String id() {
			return id;
		}
	}

	private final Reason reason;
	private final String detail;
	private final int position;

	public RuleSyntaxException(Reason reason, int position) {
		this(reason, "", position);
	}

	/** With the character or number the reason is about. */
	public RuleSyntaxException(Reason reason, String detail, int position) {
		super(reason.id() + (detail.isEmpty() ? "" : " " + detail) + " at " + position);
		this.reason = reason;
		this.detail = detail;
		this.position = position;
	}

	static RuleSyntaxException unexpected(char c, int position) {
		return new RuleSyntaxException(Reason.UNEXPECTED, String.valueOf(c), position);
	}

	public Reason reason() {
		return reason;
	}

	public String detail() {
		return detail;
	}

	public int position() {
		return position;
	}
}
