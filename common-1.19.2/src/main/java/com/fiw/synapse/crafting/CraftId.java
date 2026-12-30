package com.fiw.synapse.crafting;

import java.nio.charset.StandardCharsets;
import java.util.UUID;

import appeng.api.networking.crafting.ICraftingLink;

/** One id per crafting job. AE2 12 names its jobs with a text; the logs keep the shorter form later versions use. */
public final class CraftId {
	public static UUID of(ICraftingLink job) {
		return UUID.nameUUIDFromBytes(job.getCraftingID().getBytes(StandardCharsets.UTF_8));
	}

	private CraftId() {
	}
}
