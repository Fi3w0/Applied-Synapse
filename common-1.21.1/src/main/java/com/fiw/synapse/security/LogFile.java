package com.fiw.synapse.security;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import org.jetbrains.annotations.Nullable;

import com.fiw.synapse.AppliedSynapse;
import com.fiw.synapse.core.security.AccessLog;
import com.fiw.synapse.core.security.LogEntry;
import com.fiw.synapse.core.security.LogLines;

import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.storage.LevelResource;

import appeng.api.stacks.AEKey;

/**
 * The permanent access log: one text file per day under {@code <world>/applied_synapse/access_log/}.
 * Lines are gathered on the server thread and written once a second on a background thread,
 * so a shift-click of many stacks costs the server nothing. The mod never deletes these files.
 */
public final class LogFile {
	private static final int FLUSH_TICKS = 20;

	private record Line(LogEntry<AEKey> entry, String network) {
	}

	private static final List<Line> pending = new ArrayList<>();
	@Nullable
	private static ExecutorService writer;
	@Nullable
	private static Path folder;
	private static int ticks;

	private LogFile() {
	}

	public static void start(MinecraftServer server) {
		folder = server.getWorldPath(LevelResource.ROOT).resolve(AppliedSynapse.MOD_ID).resolve("access_log");
		writer = Executors.newSingleThreadExecutor(runnable -> {
			Thread thread = new Thread(runnable, "Applied Synapse access log");
			thread.setDaemon(true);
			return thread;
		});
		pending.clear();
		ticks = 0;
	}

	/** Server thread. */
	public static void add(LogEntry<AEKey> entry, String network) {
		if (writer != null && SecurityContent.settings.get().logFile()) {
			pending.add(new Line(entry, network));
		}
	}

	/** Server thread, every tick. */
	public static void tick() {
		if (++ticks >= FLUSH_TICKS) {
			ticks = 0;
			flush();
		}
	}

	/** Writes what is left and waits for the writer, when the server stops. */
	public static void stop() {
		flush();
		ExecutorService done = writer;
		writer = null;
		if (done != null) {
			done.shutdown();
			try {
				if (!done.awaitTermination(10, TimeUnit.SECONDS)) {
					AppliedSynapse.LOGGER.warn("The access log file writer did not finish in time");
				}
			} catch (InterruptedException e) {
				Thread.currentThread().interrupt();
			}
		}
	}

	private static void flush() {
		if (pending.isEmpty() || writer == null || folder == null) {
			return;
		}
		List<Line> batch = List.copyOf(pending);
		pending.clear();
		Path target = folder;
		long mergeMillis = SecurityContent.settings.get().mergeMillis();
		writer.execute(() -> write(target, batch, mergeMillis));
	}

	private static void write(Path target, List<Line> batch, long mergeMillis) {
		ZoneId zone = ZoneId.systemDefault();
		Map<String, List<LogEntry<AEKey>>> byNetwork = new LinkedHashMap<>();
		batch.forEach(line -> byNetwork.computeIfAbsent(line.network(), n -> new ArrayList<>()).add(line.entry()));
		Map<LocalDate, StringBuilder> byDay = new LinkedHashMap<>();
		byNetwork.forEach((network, entries) -> {
			for (LogEntry<AEKey> entry : AccessLog.merge(entries, mergeMillis)) {
				byDay.computeIfAbsent(LogLines.day(entry.time(), zone), day -> new StringBuilder())
						.append(LogLines.format(entry, entry.key().getId().toString(), network, zone))
						.append('\n');
			}
		});
		try {
			Files.createDirectories(target);
			for (var day : byDay.entrySet()) {
				Path file = target.resolve(LogLines.fileName(day.getKey()));
				String text = Files.exists(file) ? day.getValue().toString()
						: LogLines.HEADER + "\n" + day.getValue();
				Files.writeString(file, text, StandardCharsets.UTF_8, StandardOpenOption.CREATE,
						StandardOpenOption.APPEND);
			}
		} catch (IOException e) {
			AppliedSynapse.LOGGER.error("Could not write the access log file in {}", target, e);
		}
	}
}
