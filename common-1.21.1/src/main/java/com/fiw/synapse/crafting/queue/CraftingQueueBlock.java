package com.fiw.synapse.crafting.queue;

import com.fiw.synapse.machine.MachineBlock;
import com.mojang.serialization.MapCodec;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** ME network block that queues autocrafting jobs when all crafting CPUs are busy. */
public final class CraftingQueueBlock extends MachineBlock {
	public static final MapCodec<CraftingQueueBlock> CODEC = simpleCodec(CraftingQueueBlock::new);

	public CraftingQueueBlock(Properties properties) {
		super(properties);
	}

	@Override
	protected MapCodec<CraftingQueueBlock> codec() {
		return CODEC;
	}

	@Override
	public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
		return new CraftingQueueBlockEntity(pos, state);
	}
}
