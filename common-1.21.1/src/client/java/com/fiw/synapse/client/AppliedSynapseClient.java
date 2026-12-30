package com.fiw.synapse.client;

import com.fiw.synapse.AppliedSynapse;
import com.fiw.synapse.client.plush.PixelBurst;
import com.fiw.synapse.plush.PlushContent;

/**
 * Shared client-only start of the mod. The loader module calls it once. Nothing under
 * {@code src/client} is loaded on a dedicated server. The guidebook needs no code: AE2's own
 * guide collects the pages every mod keeps in {@code assets/<mod id>/ae2guide/}.
 */
public final class AppliedSynapseClient {
	private AppliedSynapseClient() {
	}

	public static void init() {
		AppliedSynapse.LOGGER.info("Client side is loading");
		PlushContent.burst = PixelBurst::show;
	}
}
