package com.fiw.synapse.core.ring;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

/**
 * Team marks: each player keeps their newest few, and every mark expires.
 *
 * @param <O> who placed a mark
 * @param <P> where it is
 */
public final class MarkBoard<O, P> {
	public static final int PER_PLAYER = 3;

	public record Mark<O, P>(O owner, String ownerName, P place, long expires) {
	}

	private final List<Mark<O, P>> marks = new ArrayList<>();

	/** Adds a mark; the owner's oldest goes when they already have {@link #PER_PLAYER}. */
	public void add(O owner, String ownerName, P place, long now, int lifetime) {
		removeExpired(now);
		List<Mark<O, P>> own = marks.stream().filter(mark -> mark.owner().equals(owner)).toList();
		if (own.size() >= PER_PLAYER) {
			marks.remove(own.get(0));
		}
		marks.add(new Mark<>(owner, ownerName, place, now + lifetime));
	}

	/** Removes the owner's marks that match, for example the one they look at. */
	public boolean remove(O owner, Predicate<P> which) {
		return marks.removeIf(mark -> mark.owner().equals(owner) && which.test(mark.place()));
	}

	public List<Mark<O, P>> live(long now) {
		removeExpired(now);
		return List.copyOf(marks);
	}

	public boolean isEmpty(long now) {
		removeExpired(now);
		return marks.isEmpty();
	}

	public void clear() {
		marks.clear();
	}

	private void removeExpired(long now) {
		marks.removeIf(mark -> mark.expires() <= now);
	}
}
