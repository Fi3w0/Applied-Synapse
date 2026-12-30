package com.fiw.synapse.client.security;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;

import org.jetbrains.annotations.Nullable;

import com.fiw.synapse.client.look.ScrollList;
import com.fiw.synapse.core.SearchedRows;
import com.fiw.synapse.core.security.LogEntry;
import com.fiw.synapse.core.security.LogLines;

import net.minecraft.network.chat.Component;

import appeng.api.stacks.AEKey;
import appeng.api.stacks.AmountFormat;

/** Access log rows: the item, who did what, and when. Newest first, filtered by a search text. */
public final class LogList {
	public static final int ROW = 18;
	private static final String KEY = "gui.applied_synapse.log.";
	private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm");
	private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("MM-dd");

	public final ScrollList list;
	private final SearchedRows<List<LogEntry<AEKey>>, LogEntry<AEKey>> rows = new SearchedRows<>(LogList::matching);
	private List<LogEntry<AEKey>> shown = List.of();
	private boolean noMatch;

	public LogList(int x, int y, int width, int rows) {
		list = new ScrollList(x, y, width, rows, ROW);
	}

	/** Keeps the lines whose player or item name contains the search text. The screen calls it each tick. */
	public void update(List<LogEntry<AEKey>> lines, String search) {
		shown = rows.of(lines, search);
		noMatch = shown.isEmpty() && !lines.isEmpty();
		list.clampTo(shown.size());
	}

	private static List<LogEntry<AEKey>> matching(List<LogEntry<AEKey>> lines, String search) {
		String needle = search.trim().toLowerCase(Locale.ROOT);
		return needle.isEmpty() ? lines
				: lines.stream().filter(e -> e.playerName().toLowerCase(Locale.ROOT).contains(needle)
						|| e.key().getDisplayName().getString().toLowerCase(Locale.ROOT).contains(needle)).toList();
	}

	/** True when there are lines, but the search text is in none of them. */
	boolean noMatch() {
		return noMatch;
	}

	public int size() {
		return shown.size();
	}

	/** The lines that match the search, newest first. */
	List<LogEntry<AEKey>> shown() {
		return shown;
	}

	public void scroll(double amount) {
		list.scroll(amount, shown.size());
	}

	/** The full line and exact time for the row under the mouse. */
	@Nullable
	public List<Component> tooltip(double mx, double my) {
		int index = list.indexAt(mx, my, shown.size());
		if (index < 0) {
			return null;
		}
		return details(shown.get(index));
	}

	static List<Component> details(LogEntry<AEKey> entry) {
		ZonedDateTime at = Instant.ofEpochMilli(entry.time()).atZone(ZoneId.systemDefault());
		return List.of(line(entry, AmountFormat.FULL),
				Component.literal(at.format(DateTimeFormatter.ISO_LOCAL_DATE) + " " + at.format(TIME)));
	}

	static Component line(LogEntry<AEKey> entry, AmountFormat format) {
		String amount = entry.key().formatAmount(entry.amount(), format);
		return Component.translatable(KEY + LogLines.action(entry), entry.playerName(), amount, entry.key().getDisplayName());
	}

	static String when(long time, LocalDate today) {
		ZonedDateTime at = Instant.ofEpochMilli(time).atZone(ZoneId.systemDefault());
		return at.toLocalDate().equals(today) ? at.format(TIME) : at.format(DATE);
	}
}
