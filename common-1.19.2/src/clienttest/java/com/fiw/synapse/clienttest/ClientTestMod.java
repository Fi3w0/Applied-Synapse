package com.fiw.synapse.clienttest;

import com.fiw.synapse.AppliedSynapse;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.LoadingOverlay;

/**
 * Starts the client tests once the game has loaded, and only when the system property
 * {@code applied_synapse.clienttest} is set ("all" or one scenario name). Dev runs only.
 */
final class ClientTestMod {
	static final String PROPERTY = "applied_synapse.clienttest";
	static final String THREAD = "synapse-clienttest";

	/** Client ticks so far; the test thread counts waits with it. */
	static volatile long ticks;
	private static boolean started;

	/** Called by the loader's {@link ClientLoader} at the end of every client tick. */
	static void tick() {
		ticks++;
		String wanted = System.getProperty(PROPERTY, "");
		if (started || wanted.isBlank() || Minecraft.getInstance().getOverlay() instanceof LoadingOverlay) {
			return;
		}
		started = true;
		Thread thread = new Thread(() -> {
			try {
				ClientTestRunner.run(wanted);
			} catch (Throwable failure) {
				// Without a result file the script reports a failure; without this it waits for its timeout.
				AppliedSynapse.LOGGER.error("The client test runner failed", failure);
				Minecraft.getInstance().execute(Minecraft.getInstance()::stop);
			}
		}, THREAD);
		thread.setDaemon(true);
		thread.start();
	}

	private ClientTestMod() {
	}
}
