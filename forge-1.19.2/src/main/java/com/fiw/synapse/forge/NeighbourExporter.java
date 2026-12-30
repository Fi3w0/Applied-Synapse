package com.fiw.synapse.forge;

import java.util.Collections;
import java.util.IdentityHashMap;

import com.fiw.synapse.stock.ItemExporter;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;

import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.fluids.capability.IFluidHandler.FluidAction;
import net.minecraftforge.items.ItemHandlerHelper;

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
		long left = amount;
		boolean simulate = mode == Actionable.SIMULATE;
		var seen = Collections.newSetFromMap(new IdentityHashMap<>());
		for (Direction side : Direction.values()) {
			BlockPos pos = from.relative(side);
			if (left <= 0 || !Platform.areBlockEntitiesTicking(level, pos) || GridHelper.getNodeHost(level, pos) != null) {
				continue;
			}
			BlockEntity be = level.getBlockEntity(pos);
			if (be == null) {
				continue;
			}
			int request = (int) Math.min(left, Integer.MAX_VALUE);
			if (key instanceof AEItemKey item) {
				var handler = be.getCapability(ForgeCapabilities.ITEM_HANDLER, side.getOpposite()).orElse(null);
				if (handler != null && seen.add(handler)) {
					var rest = ItemHandlerHelper.insertItem(handler, item.toStack(request), simulate);
					left -= com.fiw.synapse.Numbers.clamp(request - rest.getCount(), 0, request);
				}
			} else if (key instanceof AEFluidKey fluid) {
				var tank = be.getCapability(ForgeCapabilities.FLUID_HANDLER, side.getOpposite()).orElse(null);
				if (tank != null && seen.add(tank)) {
					left -= com.fiw.synapse.Numbers.clamp(tank.fill(fluid.toStack(request),
							simulate ? FluidAction.SIMULATE : FluidAction.EXECUTE), 0, request);
				}
			}
		}
		return amount - left;
	}
}
