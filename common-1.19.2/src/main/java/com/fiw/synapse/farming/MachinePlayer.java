package com.fiw.synapse.farming;

import java.util.UUID;
import java.util.function.BiFunction;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;

import appeng.util.Platform;

/**
 * The player a machine works as. It carries its owner's id, so land claims see who is behind it. This AE2
 * version has only one nameless player for all machines, so the loader makes ours.
 */
public final class MachinePlayer {
	public static BiFunction<ServerLevel, UUID, Player> make = (level, owner) -> Platform.getPlayer(level);

	static Player of(ServerLevel level, UUID owner) {
		return owner == null ? Platform.getPlayer(level) : make.apply(level, owner);
	}

	private MachinePlayer() {
	}
}
