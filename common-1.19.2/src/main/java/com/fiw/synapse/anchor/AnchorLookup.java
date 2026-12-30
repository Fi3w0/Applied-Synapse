package com.fiw.synapse.anchor;

import com.fiw.synapse.grid.NodeOwner;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import com.fiw.synapse.core.anchor.AnchorEntry;
import com.fiw.synapse.core.anchor.AnchorReport;
import com.fiw.synapse.grid.PlayerNames;

import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;

import appeng.api.networking.IGridNode;
import appeng.blockentity.spatial.SpatialAnchorBlockEntity;
import appeng.hooks.ticking.TickHandler;
import appeng.me.Grid;

/**
 * Server-side lookup of ME Spatial Anchors keeping a chunk loaded. Reads AE2's grid list, which
 * has no public API; {@link AnchorCheckerItem} catches a linkage failure.
 */
public final class AnchorLookup {
	private AnchorLookup() {
	}

	/** Inspects all active AE2 grids for Spatial Anchors force-loading {@code target}. */
	public static AnchorReport inspect(ServerLevel level, ChunkPos target) {
		MinecraftServer server = level.getServer();
		List<AnchorEntry> matches = new ArrayList<>();
		for (Grid grid : TickHandler.instance().getGridList()) {
			for (SpatialAnchorBlockEntity anchor : grid.getMachines(SpatialAnchorBlockEntity.class)) {
				if (anchor.isRemoved() || anchor.getLevel() != level) {
					continue;
				}
				if (!anchor.getLoadedChunks().contains(target)) {
					continue;
				}
				BlockPos pos = anchor.getBlockPos();
				IGridNode node = anchor.getMainNode().getNode();
				UUID ownerId = node != null ? NodeOwner.of(node) : null;
				String owner = ownerId == null ? AnchorEntry.UNKNOWN_OWNER : PlayerNames.orShortId(server, ownerId);
				matches.add(new AnchorEntry(pos.getX(), pos.getY(), pos.getZ(), owner, anchor.isActive()));
			}
		}
		return AnchorReport.of(target.x, target.z, matches);
	}
}
