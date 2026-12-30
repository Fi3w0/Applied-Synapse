package com.fiw.synapse.config;

import java.nio.file.Path;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

import com.electronwill.nightconfig.core.file.CommentedFileConfig;
import com.electronwill.nightconfig.core.file.FileWatcher;
import com.fiw.synapse.AppliedSynapse;

import net.minecraftforge.fml.config.ModConfig;

/**
 * Changes settings while the game runs. Forge 1.20.1 writes the file at every single change and reads it again
 * from another thread when it sees it change. It may then read half a file, or one from before the next change,
 * and settings go back to old values or to their defaults. So a file just written here is read again only after
 * a while without changes, and never while one is made. An edit by hand is thus late at worst.
 */
public final class ConfigWrites {
	/** Longer than Forge takes to notice a change. */
	private static final long QUIET_NANOS = TimeUnit.SECONDS.toNanos(2);

	private static final Object LOCK = new Object();

	private static long lastWrite = System.nanoTime() - QUIET_NANOS;

	/** Every change of a setting from inside the game goes through here. */
	public static void change(Runnable change) {
		synchronized (LOCK) {
			try {
				change.run();
			} finally {
				lastWrite = System.nanoTime();
			}
		}
	}

	/** To be called once the file was read for the first time. */
	public static void guard(ModConfig config) {
		if (config.getConfigData() instanceof CommentedFileConfig file) {
			guard(file.getNioPath());
		}
	}

	private static void guard(Path file) {
		try {
			var watcher = FileWatcher.defaultInstance();
			var files = FileWatcher.class.getDeclaredField("watchedFiles");
			files.setAccessible(true);
			Object watched = ((Map<?, ?>) files.get(watcher)).get(file.toAbsolutePath());
			if (watched == null) {
				return;
			}
			var handler = watched.getClass().getDeclaredField("changeHandler");
			handler.setAccessible(true);
			Runnable reload = (Runnable) handler.get(watched);
			AtomicBoolean waiting = new AtomicBoolean();
			watcher.setWatch(file, () -> readWhenQuiet(reload, waiting));
		} catch (Exception e) {
			AppliedSynapse.LOGGER.warn("Cannot guard {} while settings change: {}", file.getFileName(), e.toString());
		}
	}

	private static void readWhenQuiet(Runnable reload, AtomicBoolean waiting) {
		synchronized (LOCK) {
			long left = QUIET_NANOS - (System.nanoTime() - lastWrite);
			if (left < 0) {
				reload.run();
			} else if (waiting.compareAndSet(false, true)) {
				CompletableFuture.delayedExecutor(left + 1, TimeUnit.NANOSECONDS).execute(() -> {
					waiting.set(false);
					readWhenQuiet(reload, waiting);
				});
			}
		}
	}

	private ConfigWrites() {
	}
}
