package com.fiw.synapse;

import java.util.function.Predicate;

import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.player.Player;

/** Whether a player's head is in something they cannot breathe. The loader replaces it where mods add such fluids. */
public final class Breath {
	/** As vanilla decides whether to show the bubbles. */
	public static Predicate<Player> held = player -> player.isEyeInFluid(FluidTags.WATER);

	private Breath() {
	}
}
