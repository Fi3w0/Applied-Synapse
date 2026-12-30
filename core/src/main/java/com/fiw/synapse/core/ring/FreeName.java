package com.fiw.synapse.core.ring;

import java.util.Collection;
import java.util.function.IntFunction;

/** Numbered names, such as "Waypoint 3", that no entry of a list has yet. */
public final class FreeName {
	private FreeName() {
	}

	/** The name with the lowest number from 1 up that is not taken. */
	public static String next(Collection<String> taken, IntFunction<String> name) {
		// One more number than there are names: at least one is free.
		for (int number = 1; number <= taken.size(); number++) {
			String candidate = name.apply(number);
			if (!taken.contains(candidate)) {
				return candidate;
			}
		}
		return name.apply(taken.size() + 1);
	}
}
