package com.fiw.synapse.core.security;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Test;

class AccessLogTest {
	private static final UUID ANN = UUID.fromString("00000000-0000-0000-0000-000000000001");
	private static final UUID BOB = UUID.fromString("00000000-0000-0000-0000-000000000002");

	private static LogEntry<String> take(long time, UUID who, String key, long amount) {
		return LogEntry.move(time, who, who == ANN ? "Ann" : "Bob", LogEntry.Action.TAKE, key, amount);
	}

	@Test
	void repeatedTakesWithinTheWindowMerge() {
		var log = new AccessLog<String>(10, 5_000);
		log.add(take(1_000, ANN, "iron", 64));
		log.add(take(2_000, ANN, "iron", 64));
		log.add(take(6_500, ANN, "iron", 10));
		assertEquals(1, log.lines().size());
		assertEquals(138, log.lines().get(0).amount());
		assertEquals(6_500, log.lines().get(0).time());
	}

	@Test
	void otherPlayerItemActionOrLateTakeStartsANewLine() {
		var log = new AccessLog<String>(10, 5_000);
		log.add(take(0, ANN, "iron", 1));
		log.add(take(1, BOB, "iron", 1));
		log.add(take(2, BOB, "gold", 1));
		log.add(LogEntry.move(3, BOB, "Bob", LogEntry.Action.INSERT, "gold", 1));
		log.add(LogEntry.move(10_000, BOB, "Bob", LogEntry.Action.INSERT, "gold", 1));
		assertEquals(5, log.lines().size());
		assertEquals("Bob", log.lines().get(0).playerName());
	}

	@Test
	void craftLinesNeverMergeAndChangeState() {
		var log = new AccessLog<String>(10, 5_000);
		UUID job = UUID.randomUUID();
		log.add(LogEntry.craft(0, ANN, "Ann", "iron_block", 4, job));
		log.add(LogEntry.craft(1, ANN, "Ann", "iron_block", 4, UUID.randomUUID()));
		assertEquals(2, log.lines().size());
		int before = log.version();
		assertTrue(log.setCraftState(job, LogEntry.CraftState.FINISHED));
		assertEquals(LogEntry.CraftState.FINISHED, log.lines().get(1).state());
		assertTrue(log.version() != before);
		assertFalse(log.setCraftState(UUID.randomUUID(), LogEntry.CraftState.CANCELLED));
	}

	@Test
	void oldestLinesDropAtCapacity() {
		var log = new AccessLog<String>(2, 0);
		log.add(take(0, ANN, "a", 1));
		log.add(take(1, ANN, "b", 1));
		log.add(take(2, ANN, "c", 1));
		assertEquals(List.of("c", "b"), log.lines().stream().map(LogEntry::key).toList());
		log.load(List.of(take(5, ANN, "x", 1), take(4, ANN, "y", 1), take(3, ANN, "z", 1)));
		assertEquals(List.of("x", "y"), log.lines().stream().map(LogEntry::key).toList());
	}

	@Test
	void batchMergeKeepsOrder() {
		var merged = AccessLog.merge(List.of(take(0, ANN, "iron", 1), take(1, ANN, "iron", 2), take(2, BOB, "iron", 3),
				take(3, ANN, "iron", 4)), 5_000);
		assertEquals(List.of(3L, 3L, 4L), merged.stream().map(LogEntry::amount).toList());
	}

	@Test
	void fileLineHasEveryColumn() {
		var line = LogLines.format(take(0, ANN, "minecraft:iron_ingot", 64), "minecraft:iron_ingot",
				"minecraft:overworld 1 2 3", ZoneOffset.UTC);
		assertEquals("1970-01-01T00:00:00Z\tminecraft:overworld 1 2 3\tAnn\t" + ANN
				+ "\ttake\t64\tminecraft:iron_ingot", line);
		assertEquals(LogLines.HEADER.split("\t").length, line.split("\t").length);
		var craft = LogEntry.craft(0, ANN, "Ann\tX", "k", 1, UUID.randomUUID()).withState(LogEntry.CraftState.CANCELLED);
		assertTrue(LogLines.format(craft, "k", "n", ZoneOffset.UTC).contains("\tAnn X\t"));
		assertEquals("craft_cancelled", LogLines.action(craft));
		assertEquals("access-1970-01-01.log", LogLines.fileName(LogLines.day(0, ZoneOffset.UTC)));
	}

	@Test
	void mergedAmountsStopAtTheLargestLong() {
		var log = new AccessLog<String>(2, 5_000);
		log.add(take(0, ANN, "iron", Long.MAX_VALUE));
		log.add(take(1, ANN, "iron", 64));
		assertEquals(Long.MAX_VALUE, log.lines().get(0).amount());
	}

	@Test
	void aClockSetBackStartsANewLine() {
		var hourAgo = List.of(take(3_600_000, ANN, "iron", 1), take(0, ANN, "iron", 1), take(-4_000, ANN, "iron", 1));
		var log = new AccessLog<String>(10, 5_000);
		hourAgo.forEach(log::add);
		assertEquals(List.of(2L, 1L), log.lines().stream().map(LogEntry::amount).toList());
		assertEquals(List.of(1L, 2L), AccessLog.merge(hourAgo, 5_000).stream().map(LogEntry::amount).toList());
	}

	@Test
	void timesAtTheEndsOfTheRangeDoNotMerge() {
		var log = new AccessLog<String>(10, 5_000);
		log.add(take(Long.MIN_VALUE, ANN, "iron", 1));
		log.add(take(1_000, ANN, "iron", 1));
		log.add(take(Long.MAX_VALUE, ANN, "iron", 1));
		log.add(take(-1_000, ANN, "iron", 1));
		assertEquals(4, log.lines().size());
	}
}
