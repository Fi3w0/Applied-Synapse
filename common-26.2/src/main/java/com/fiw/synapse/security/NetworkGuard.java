package com.fiw.synapse.security;

import java.util.UUID;

import org.jetbrains.annotations.Nullable;

import appeng.api.networking.IGrid;
import appeng.api.networking.IGridNode;
import appeng.api.networking.IGridService;

/** Per-network view of the Security Station guarding it, if any. */
public interface NetworkGuard extends IGridService {
	static NetworkGuard of(IGrid grid) {
		return grid.getService(NetworkGuard.class);
	}

	/** The station that guards the network: the first one placed, among stations with an owner. */
	@Nullable
	SecurityStationBlockEntity station();

	/** Whether the station leaves this device linked to the network. Without a station every device is. */
	boolean accepts(IGridNode device);

	default boolean isGuarded() {
		return station() != null;
	}

	/** True when the guarding station has remote lockdown turned on. */
	default boolean isLockdown() {
		SecurityStationBlockEntity station = station();
		return station != null && station.isLockdown();
	}

	/** True when the network has a guarding station owned by {@code player}. */
	default boolean isOwner(UUID player) {
		SecurityStationBlockEntity station = station();
		return station != null && station.trust() != null && station.trust().isOwner(player);
	}

	/** True on an unguarded network, else for the owner and (unless in lockdown) trusted players. */
	default boolean mayUse(UUID player) {
		SecurityStationBlockEntity station = station();
		if (station == null) {
			return true;
		}
		return station.isLockdown() ? station.trust().isOwner(player) : station.trust().isTrusted(player);
	}
}
