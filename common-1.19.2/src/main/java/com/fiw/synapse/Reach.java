package com.fiw.synapse;

import java.util.function.ToDoubleFunction;

import net.minecraft.world.entity.player.Player;

/** How far a player reaches blocks. The loader replaces it where mods can change that. */
public final class Reach {
	/** Vanilla's own numbers. */
	public static ToDoubleFunction<Player> blocks = player -> player.isCreative() ? 5 : 4.5;

	private Reach() {
	}
}
