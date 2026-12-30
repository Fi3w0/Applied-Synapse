package com.fiw.synapse.neoforge;

import com.fiw.synapse.stock.ItemExporter;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;

import net.neoforged.neoforge.capabilities.BlockCapability;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.resource.Resource;
import net.neoforged.neoforge.transfer.transaction.Transaction;

import appeng.api.config.Actionable;
import appeng.api.networking.GridHelper;
import appeng.api.stacks.AEFluidKey;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.AEKey;
import appeng.util.Platform;

/** Exports excess items or fluids into inventories and tanks on the six faces. */
final class NeighbourExporter implements ItemExporter {
	@Override
	public long export(ServerLevel level, BlockPos from, AEKey key, long amount, Actionable mode) {
		if (key instanceof AEItemKey item) {
			return export(level, from, Capabilities.Item.BLOCK, ItemResource.of(item.toStack()), amount, mode);
		}
		if (key instanceof AEFluidKey fluid) {
			return export(level, from, Capabilities.Fluid.BLOCK, fluid.toResource(), amount, mode);
		}
		return 0;
	}

	/** One transaction for all faces, so an inventory reached from two of them offers its room once. */
	private static <R extends Resource> long export(ServerLevel level, BlockPos from,
			BlockCapability<ResourceHandler<R>, Direction> capability, R resource, long amount, Actionable mode) {
		long left = amount;
		try (Transaction transaction = Transaction.openRoot()) {
			for (Direction side : Direction.values()) {
				BlockPos pos = from.relative(side);
				// Skip unloaded or non-ticking chunks and network devices (an interface returns items back).
				if (left <= 0 || !Platform.areBlockEntitiesTicking(level, pos)
						|| GridHelper.getNodeHost(level, pos) != null) {
					continue;
				}
				ResourceHandler<R> handler = level.getCapability(capability, pos, side.getOpposite());
				if (handler != null) {
					int request = (int) Math.min(left, Integer.MAX_VALUE);
					left -= Math.clamp(handler.insert(resource, request, transaction), 0, request);
				}
			}
			if (mode == Actionable.MODULATE) {
				transaction.commit();
			}
		}
		return amount - left;
	}
}
