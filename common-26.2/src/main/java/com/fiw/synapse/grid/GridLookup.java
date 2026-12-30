package com.fiw.synapse.grid;

import org.jetbrains.annotations.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;

import appeng.api.networking.GridHelper;
import appeng.api.networking.IGrid;
import appeng.api.networking.IGridNode;
import appeng.api.networking.IInWorldGridNodeHost;

/** Finds the ME network a block belongs to, for tools linked to a network by clicking a device. */
public final class GridLookup {
	private GridLookup() {
	}

	/**
	 * The grid of the device at {@code pos}, preferring an active node, or null when the block is
	 * unloaded or not an ME device.
	 */
	@Nullable
	public static IGrid find(ServerLevel level, BlockPos pos) {
		if (!level.isLoaded(pos)) {
			return null;
		}
		IInWorldGridNodeHost host = GridHelper.getNodeHost(level, pos);
		if (host == null) {
			return null;
		}
		IGrid fallback = null;
		IGridNode center = host.getGridNode(null);
		if (center != null && center.getGrid() != null) {
			if (center.isActive()) {
				return center.getGrid();
			}
			fallback = center.getGrid();
		}
		for (Direction dir : Direction.values()) {
			IGridNode node = host.getGridNode(dir);
			if (node != null && node.getGrid() != null) {
				if (node.isActive()) {
					return node.getGrid();
				}
				if (fallback == null) {
					fallback = node.getGrid();
				}
			}
		}
		return fallback;
	}
}
