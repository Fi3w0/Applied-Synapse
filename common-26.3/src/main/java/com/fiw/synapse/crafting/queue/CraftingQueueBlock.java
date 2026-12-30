package com.fiw.synapse.crafting.queue;

import com.fiw.synapse.machine.MachineBlock;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** ME network block that queues autocrafting jobs when all crafting CPUs are busy. */
public final class CraftingQueueBlock extends MachineBlock {
	public CraftingQueueBlock(Properties properties) {
		super(properties);
	}

	@Override
	public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
		return new CraftingQueueBlockEntity(pos, state);
	}
}
