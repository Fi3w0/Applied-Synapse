package com.fiw.synapse.neoforge.clienttest;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ConcurrentLinkedQueue;

import org.apache.logging.log4j.Level;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.core.LogEvent;
import org.apache.logging.log4j.core.Logger;
import org.apache.logging.log4j.core.appender.AbstractAppender;
import org.apache.logging.log4j.core.config.Property;

/**
 * Errors of the mod that the game only logs. Minecraft swallows an exception thrown while it
 * handles a packet, so a menu can be broken on the server while its screen still opens.
 */
final class LogWatch extends AbstractAppender {
	private static final String OURS = "com.fiw.synapse";
	private final ConcurrentLinkedQueue<String> errors = new ConcurrentLinkedQueue<>();

	private LogWatch() {
		super("synapse-clienttest", null, null, true, Property.EMPTY_ARRAY);
	}

	static LogWatch listen() {
		LogWatch watch = new LogWatch();
		watch.start();
		((Logger) LogManager.getRootLogger()).addAppender(watch);
		return watch;
	}

	@Override
	public void append(LogEvent event) {
		// The runner logs the failures of its scenarios itself.
		if (!event.getLevel().isMoreSpecificThan(Level.WARN) || event.getThrown() == null
				|| event.getThreadName().equals(ClientTestMod.THREAD)) {
			return;
		}
		for (Throwable cause = event.getThrown(); cause != null; cause = cause.getCause()) {
			for (StackTraceElement at : cause.getStackTrace()) {
				if (at.getClassName().startsWith(OURS)) {
					errors.add(cause + " at " + at);
					return;
				}
			}
		}
	}

	/** What was logged since the last call. */
	List<String> take() {
		List<String> taken = new ArrayList<>();
		for (String error = errors.poll(); error != null; error = errors.poll()) {
			taken.add(error);
		}
		return taken;
	}
}
