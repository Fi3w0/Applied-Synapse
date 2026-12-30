package com.fiw.synapse;

import com.fiw.synapse.core.ModInfo;

import net.minecraft.resources.ResourceLocation;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Shared start of the mod. The loader module calls {@link #init()} once while the game
 * starts, on the client and on a dedicated server.
 */
public final class AppliedSynapse {
	public static final String MOD_ID = ModInfo.MOD_ID;
	public static final Logger LOGGER = LoggerFactory.getLogger(ModInfo.NAME);

	private AppliedSynapse() {
	}

	public static void init() {
		LOGGER.info("{} is loading", ModInfo.NAME);
	}

	/** An id in this mod's namespace, for example {@code applied_synapse:stock_keeper}. */
	public static ResourceLocation id(String path) {
		return ResourceLocation.fromNamespaceAndPath(MOD_ID, path);
	}
}
