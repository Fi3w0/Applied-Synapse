package com.fiw.synapse.security;

import java.util.UUID;

import org.jetbrains.annotations.Nullable;

import com.fiw.synapse.core.security.LogEntry;
import com.fiw.synapse.ring.CraftDonePayload;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;

import appeng.api.features.IPlayerRegistry;
import appeng.api.networking.IGrid;
import appeng.api.stacks.GenericStack;
import appeng.core.network.clientbound.CraftingJobStatusPacket;

/** Turns the job notices of crafting CPUs into craft history lines. Called from the job mixins. */
public final class CraftHistory {
	private CraftHistory() {
	}

	public static void record(@Nullable IGrid grid, Level where, @Nullable Integer playerId,
			@Nullable GenericStack output, UUID craftId, CraftingJobStatusPacket.Status status) {
		// Jobs started by machines have no player and are not part of the history.
		if (playerId == null || output == null) {
			return;
		}
		if (grid == null || !(where instanceof ServerLevel level)) {
			return;
		}
		UUID player = IPlayerRegistry.getMapping(level.getServer()).getProfileId(playerId);
		if (player == null) {
			return;
		}
		LogEntry.CraftState state = switch (status) {
			case STARTED -> LogEntry.CraftState.REQUESTED;
			case FINISHED -> LogEntry.CraftState.FINISHED;
			case CANCELLED -> LogEntry.CraftState.CANCELLED;
		};
		if (state == LogEntry.CraftState.FINISHED && level.getServer().getPlayerList().getPlayer(player) != null) {
			CraftDonePayload.send(level.getServer().getPlayerList().getPlayer(player), grid, output);
		}
		AccessRecorder.craft(grid, player, output, craftId, state);
	}
}
