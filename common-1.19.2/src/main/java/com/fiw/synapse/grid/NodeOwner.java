package com.fiw.synapse.grid;

import java.util.UUID;

import org.jetbrains.annotations.Nullable;

import appeng.api.features.IPlayerRegistry;
import appeng.api.networking.IGridNode;

/** Who placed a device. This AE2 version gives out only its own number for the player. */
public final class NodeOwner {
	/** The player's id, or null when nobody placed the device. */
	@Nullable
	public static UUID of(IGridNode node) {
		int number = node.getOwningPlayerId();
		return number < 0 ? null : IPlayerRegistry.getMapping(node.getLevel()).getProfileId(number);
	}

	private NodeOwner() {
	}
}
