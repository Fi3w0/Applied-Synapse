package com.fiw.synapse.security;

import java.util.UUID;

import org.jetbrains.annotations.Nullable;

import com.fiw.synapse.admin.FeatureToggleManager;
import com.fiw.synapse.codec.LightKeys;
import com.fiw.synapse.community.CommunityTerminalPart;
import com.fiw.synapse.core.admin.FeatureId;
import com.fiw.synapse.core.security.LogEntry;
import com.fiw.synapse.grid.PlayerNames;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;

import appeng.api.networking.IGrid;
import appeng.api.networking.IGridNode;
import appeng.api.stacks.AEKey;
import appeng.api.stacks.GenericStack;

/**
 * Where log lines go: the guarding Security Station, the Community Terminal they went through,
 * and the log file. On a network with neither, nothing is recorded.
 */
public final class AccessRecorder {
	private AccessRecorder() {
	}

	/** A take or insert by a player through a terminal on the network of {@code node}. */
	public static void moved(@Nullable IGridNode node, Object host, ServerPlayer player, LogEntry.Action action,
			GenericStack moved) {
		if (!FeatureToggleManager.isEnabled(FeatureId.ACCESS_LOG)) {
			return;
		}
		NetworkGuard guard = GuardRules.guardOf(node);
		SecurityStationBlockEntity station = guard == null ? null : guard.station();
		CommunityTerminalPart terminal = host instanceof CommunityTerminalPart part ? part : null;
		if (station == null && terminal == null) {
			return;
		}
		LogEntry<AEKey> entry = LogEntry.move(System.currentTimeMillis(), player.getUUID(),
				player.getGameProfile().getName(), action, LightKeys.of(moved.what(), player.registryAccess()),
				moved.amount());
		if (station != null) {
			station.record(entry);
		}
		if (terminal != null) {
			terminal.record(entry);
		}
		LogFile.add(entry, station != null
				? place(station.getLevel(), station.getBlockPos())
				: place(terminal.getLevel(), terminal.getBlockEntity().getBlockPos()));
	}

	/** A crafting job a player started, finished or that was cancelled, on a guarded network. */
	public static void craft(@Nullable IGrid grid, UUID player, GenericStack output, UUID craftId,
			LogEntry.CraftState state) {
		SecurityStationBlockEntity station = grid == null ? null : NetworkGuard.of(grid).station();
		if (station == null || station.getLevel() == null) {
			return;
		}
		if (!FeatureToggleManager.isEnabled(FeatureId.ACCESS_LOG)) {
			// Nothing new is written, but a job already in the log still gets its outcome.
			if (state != LogEntry.CraftState.REQUESTED) {
				station.setCraftState(craftId, state);
			}
			return;
		}
		String name = PlayerNames.find(station.getLevel().getServer(), player).orElse(player.toString());
		LogEntry<AEKey> entry = LogEntry.craft(System.currentTimeMillis(), player, name,
				LightKeys.of(output.what(), station.getLevel().registryAccess()), output.amount(), craftId);
		if (state == LogEntry.CraftState.REQUESTED) {
			station.record(entry);
		} else {
			station.setCraftState(craftId, state);
			entry = new LogEntry<>(entry.time(), player, name, LogEntry.Action.CRAFT, entry.key(), output.amount(),
					state, craftId);
		}
		LogFile.add(entry, place(station.getLevel(), station.getBlockPos()));
	}

	private static String place(Level level, BlockPos pos) {
		return level.dimension().location() + " " + pos.getX() + " " + pos.getY() + " " + pos.getZ();
	}
}
