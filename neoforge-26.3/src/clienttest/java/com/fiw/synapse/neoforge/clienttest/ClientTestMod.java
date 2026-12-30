package com.fiw.synapse.neoforge.clienttest;

import com.fiw.synapse.AppliedSynapse;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.LoadingOverlay;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;

/**
 * Starts the client tests once the game has loaded, and only when the system property
 * {@code applied_synapse.clienttest} is set ("all" or one scenario name). Dev runs only.
 */
@EventBusSubscriber(modid = AppliedSynapse.MOD_ID, value = Dist.CLIENT)
final class ClientTestMod {
	static final String PROPERTY = "applied_synapse.clienttest";
	static final String THREAD = "synapse-clienttest";

	/** Client ticks so far; the test thread counts waits with it. */
	static volatile long ticks;
	private static boolean started;

	@SubscribeEvent
	static void tick(ClientTickEvent.Post event) {
		ticks++;
		String wanted = System.getProperty(PROPERTY, "");
		if (started || wanted.isBlank() || Minecraft.getInstance().gui.overlay() instanceof LoadingOverlay) {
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
