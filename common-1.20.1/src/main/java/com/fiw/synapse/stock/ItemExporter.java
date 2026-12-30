package com.fiw.synapse.stock;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;

import appeng.api.config.Actionable;
import appeng.api.stacks.AEKey;

/** Puts excess items or fluids into inventories and tanks next to a block. The loader module provides it. */
public interface ItemExporter {
	/** How much of {@code amount} the neighbours take, or would take when only simulated. */
	long export(ServerLevel level, BlockPos from, AEKey key, long amount, Actionable mode);
}
