package com.fiw.synapse.core;

/**
 * Facts about the mod that need no Minecraft classes.
 *
 * <p>The same id and name are written in the root {@code gradle.properties}, which fills in
 * the loader metadata file. {@code ModInfoTest} fails when the two disagree.
 */
public final class ModInfo {
	/** Mod id, and the namespace of every block, item and asset. */
	public static final String MOD_ID = "applied_synapse";

	/** Name shown to players. */
	public static final String NAME = "Applied Synapse";

	private ModInfo() {
	}
}
