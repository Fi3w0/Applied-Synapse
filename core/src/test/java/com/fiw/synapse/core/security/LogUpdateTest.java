package com.fiw.synapse.core.security;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Test;

class LogUpdateTest {
	private static final UUID WHO = new UUID(0, 1);
	private static final int SHOWN = 5;

	private final AccessLog<String> log = new AccessLog<>(8, 10);
	private List<LogEntry<String>> server = List.of();
	private List<LogEntry<String>> client = List.of();

	private static LogEntry<String> take(long time, String what) {
		return LogEntry.move(time, WHO, "Visitor", LogEntry.Action.TAKE, what, 1);
	}

	/** Sends what changed and returns how many lines went out. */
	private int send() {
		List<LogEntry<String>> now = log.newest(SHOWN);
		var update = LogUpdate.between(server, now);
		server = now;
		client = update.applyTo(client);
		assertEquals(now, client);
		return update.first().size();
	}

	@Test
	void onlyNewLinesGoOut() {
		assertEquals(0, send());
		for (int i = 0; i < 20; i++) {
			log.add(take(i * 100L, "item" + i));
			assertEquals(1, send());
		}
		log.add(take(5_000, "a"));
		log.add(take(6_000, "b"));
		assertEquals(2, send());
		assertEquals(0, send());
	}

	@Test
	void aLineThatGrewGoesOutAgain() {
		log.add(take(0, "a"));
		log.add(take(100, "b"));
		send();
		log.add(take(105, "b"));
		assertEquals(1, send());
	}

	@Test
	void aCraftThatEndedFurtherDown() {
		UUID craft = new UUID(0, 9);
		log.add(take(0, "a"));
		log.add(LogEntry.craft(100, WHO, "Visitor", "b", 1, craft));
		log.add(take(200, "c"));
		send();
		log.setCraftState(craft, LogEntry.CraftState.FINISHED);
		assertEquals(2, send());
	}

	@Test
	void moreThanTheScreenShowsAtOnce() {
		send();
		for (int i = 0; i < 12; i++) {
			log.add(take(i * 100L, "item" + i));
		}
		assertEquals(SHOWN, send());
	}

	@Test
	void aWrongUpdateFailsNothing() {
		var update = new LogUpdate<>(List.of(take(0, "a")), Integer.MAX_VALUE, Integer.MAX_VALUE);
		assertEquals(1, update.applyTo(List.of(take(0, "b"))).size());
		assertEquals(List.of(), new LogUpdate<String>(List.of(), -4, -4).applyTo(List.of()));
	}
}
