package com.fiw.synapse.core.filter;

import java.util.ArrayList;
import java.util.List;

/**
 * A compiled tag expression. Syntax: tags such as {@code #c:ingots} (the {@code #} is optional
 * and a missing namespace means {@code minecraft}), {@code *} as a wildcard inside a tag,
 * {@code !} for not, {@code &} for and, {@code |} for or, and parentheses. {@code !} binds
 * tightest, then {@code &}, then {@code |}. Example: {@code #c:armors & !(#c:armors/horse | #c:armors/wolf)}.
 */
public final class TagExpression {
	public static final int MAX_LENGTH = 256;

	private final String text;
	private final Node root;
	private final List<String> tags;

	private TagExpression(String text, Node root, List<String> tags) {
		this.text = text;
		this.root = root;
		this.tags = List.copyOf(tags);
	}

	public static TagExpression parse(String text) throws RuleSyntaxException {
		if (text == null) {
			throw new RuleSyntaxException(RuleSyntaxException.Reason.TAG_MISSING, 0);
		}
		if (text.length() > MAX_LENGTH) {
			throw new RuleSyntaxException(RuleSyntaxException.Reason.TOO_LONG,
					Integer.toString(MAX_LENGTH), MAX_LENGTH);
		}
		Parser parser = new Parser(text);
		Node root = parser.or();
		parser.skipSpace();
		if (!parser.atEnd()) {
			throw RuleSyntaxException.unexpected(parser.peek(), parser.pos);
		}
		return new TagExpression(text, root, parser.tags);
	}

	public boolean matches(KeyFacts facts) {
		return root.test(facts);
	}

	public String text() {
		return text;
	}

	/** The tags named in full, without those that have a wildcard. */
	public List<String> tags() {
		return tags;
	}

	/** Iterative glob matcher for {@code *} wildcards; avoids regex backtracking on adversarial inputs. */
	static boolean globMatch(String pattern, String value) {
		int pi = 0;
		int vi = 0;
		int star = -1;
		int match = 0;
		while (vi < value.length()) {
			if (pi < pattern.length() && pattern.charAt(pi) == '*') {
				star = pi++;
				match = vi;
			} else if (pi < pattern.length() && pattern.charAt(pi) == value.charAt(vi)) {
				pi++;
				vi++;
			} else if (star >= 0) {
				pi = star + 1;
				vi = ++match;
			} else {
				return false;
			}
		}
		while (pi < pattern.length() && pattern.charAt(pi) == '*') {
			pi++;
		}
		return pi == pattern.length();
	}

	private interface Node {
		boolean test(KeyFacts facts);
	}

	private record Exact(String tag) implements Node {
		@Override
		public boolean test(KeyFacts facts) {
			return facts.hasTag(tag);
		}
	}

	private record Wildcard(String pattern) implements Node {
		@Override
		public boolean test(KeyFacts facts) {
			for (String tag : facts.tags()) {
				if (globMatch(pattern, tag)) {
					return true;
				}
			}
			return false;
		}
	}

	private record Not(Node inner) implements Node {
		@Override
		public boolean test(KeyFacts facts) {
			return !inner.test(facts);
		}
	}

	private record And(Node left, Node right) implements Node {
		@Override
		public boolean test(KeyFacts facts) {
			return left.test(facts) && right.test(facts);
		}
	}

	private record Or(Node left, Node right) implements Node {
		@Override
		public boolean test(KeyFacts facts) {
			return left.test(facts) || right.test(facts);
		}
	}

	private static final class Parser {
		private final String text;
		private final List<String> tags = new ArrayList<>();
		private int pos;

		Parser(String text) {
			this.text = text;
		}

		Node or() throws RuleSyntaxException {
			Node node = and();
			while (accept('|')) {
				node = new Or(node, and());
			}
			return node;
		}

		Node and() throws RuleSyntaxException {
			Node node = unary();
			while (accept('&')) {
				node = new And(node, unary());
			}
			return node;
		}

		Node unary() throws RuleSyntaxException {
			if (accept('!')) {
				return new Not(unary());
			}
			if (accept('(')) {
				Node inner = or();
				if (!accept(')')) {
					throw new RuleSyntaxException(RuleSyntaxException.Reason.PARENTHESIS_MISSING, pos);
				}
				return inner;
			}
			return tag();
		}

		Node tag() throws RuleSyntaxException {
			skipSpace();
			accept('#');
			int start = pos;
			while (!atEnd() && isTagChar(peek())) {
				pos++;
			}
			if (start == pos) {
				throw atEnd() ? new RuleSyntaxException(RuleSyntaxException.Reason.TAG_MISSING, pos)
						: RuleSyntaxException.unexpected(peek(), pos);
			}
			String id = TagIds.validateId(text.substring(start, pos), start, true);
			if (id.contains("*")) {
				return new Wildcard(id);
			}
			tags.add(id);
			return new Exact(id);
		}

		boolean accept(char c) {
			skipSpace();
			if (!atEnd() && peek() == c) {
				pos++;
				return true;
			}
			return false;
		}

		void skipSpace() {
			while (!atEnd() && Character.isWhitespace(peek())) {
				pos++;
			}
		}

		boolean atEnd() {
			return pos >= text.length();
		}

		char peek() {
			return text.charAt(pos);
		}

		private static boolean isTagChar(char c) {
			return TagIds.isPathChar(c, true) || c == ':';
		}
	}
}
