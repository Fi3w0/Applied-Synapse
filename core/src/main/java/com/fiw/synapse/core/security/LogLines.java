package com.fiw.synapse.core.security;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;

/**
 * Text form of the access log file: one file per day, one tab-separated line per action:
 * time, network, player name, player id, action, amount, item or fluid id.
 */
public final class LogLines {
	public static final String HEADER = "time\tnetwork\tplayer\tplayer_id\taction\tamount\tkey";
	private static final DateTimeFormatter TIME = DateTimeFormatter.ISO_OFFSET_DATE_TIME;

	private LogLines() {
	}

	public static String fileName(LocalDate day) {
		return "access-" + day + ".log";
	}

	public static LocalDate day(long millis, ZoneId zone) {
		return Instant.ofEpochMilli(millis).atZone(zone).toLocalDate();
	}

	/**
	 * @param keyId   the registry id of what was moved, for example {@code minecraft:iron_ingot}
	 * @param network where the network's Security Station or terminal is, for example
	 *                {@code minecraft:overworld 10 64 -3}
	 */
	public static <K> String format(LogEntry<K> entry, String keyId, String network, ZoneId zone) {
		return String.join("\t",
				Instant.ofEpochMilli(entry.time()).atZone(zone).withNano(0).format(TIME),
				clean(network),
				clean(entry.playerName()),
				entry.player().toString(),
				action(entry),
				Long.toString(entry.amount()),
				clean(keyId));
	}

	/** What happened, as written in the log file and at the end of the lang key for it. */
	public static String action(LogEntry<?> entry) {
		return switch (entry.action()) {
			case TAKE -> "take";
			case INSERT -> "insert";
			case CRAFT -> switch (entry.state()) {
				case FINISHED -> "craft_finished";
				case CANCELLED -> "craft_cancelled";
				default -> "craft";
			};
		};
	}

	private static String clean(String text) {
		return text.replace('\t', ' ').replace('\n', ' ').replace('\r', ' ');
	}
}
