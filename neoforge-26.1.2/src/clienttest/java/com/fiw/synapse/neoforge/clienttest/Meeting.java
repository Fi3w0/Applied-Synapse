package com.fiw.synapse.neoforge.clienttest;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.function.BooleanSupplier;

/**
 * Where the two clients of {@code scripts/clienttest-duo} wait for each other: a folder with one empty file per step
 * a client has done. Nothing goes through the game, so a step says nothing about what the game sent.
 */
final class Meeting {
	/** The other client may still be starting. */
	private static final long SECONDS = 300;
	/** More than any screen takes to show what the server has. */
	private static final long SCREEN_SECONDS = 10;
	private static final String FAILED = "failed";
	private final List<String> missed = new ArrayList<>();
	private final TestClient test;
	private final Path folder;

	Meeting(TestClient test) {
		this.test = test;
		String at = System.getProperty("applied_synapse.clienttest.meeting", "");
		test.check(!at.isEmpty(), "start this with scripts/clienttest-duo");
		folder = Path.of(at);
	}

	/** Tells the other client that this step is done. */
	void done(String step) {
		try {
			Files.createFile(folder.resolve(step));
		} catch (IOException e) {
			throw new IllegalStateException("step " + step, e);
		}
	}

	void await(String step) {
		long end = System.nanoTime() + TimeUnit.SECONDS.toNanos(SECONDS);
		while (!Files.exists(folder.resolve(step))) {
			test.check(!Files.exists(folder.resolve(FAILED)), "the other client failed before: " + step);
			test.check(System.nanoTime() < end, "the other client never did: " + step);
			test.waitTicks(1);
		}
	}

	/** Waits until this client shows something. If it never does the rest still runs, and the scenario fails at its end. */
	void expect(String what, BooleanSupplier shown) {
		long end = System.nanoTime() + TimeUnit.SECONDS.toNanos(SCREEN_SECONDS);
		while (!test.client(shown::getAsBoolean)) {
			if (System.nanoTime() > end) {
				missed.add(what);
				return;
			}
			test.waitTicks(1);
		}
	}

	/** Runs this client's part; when it fails, the other one stops waiting. */
	void run(Runnable part) {
		try {
			part.run();
			test.check(missed.isEmpty(), "never shown: " + String.join("; ", missed));
		} catch (Throwable failure) {
			missed.forEach(what -> failure.addSuppressed(new AssertionError("never shown: " + what)));
			try {
				Files.write(folder.resolve(FAILED), new byte[0]);
			} catch (IOException e) {
				failure.addSuppressed(e);
			}
			throw failure;
		}
	}
}
