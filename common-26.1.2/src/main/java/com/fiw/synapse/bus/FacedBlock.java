package com.fiw.synapse.bus;

import org.jetbrains.annotations.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** The block a bus found its inventory in, to notice when another one stands there. */
final class FacedBlock {
	@Nullable
	private BlockState state;
	@Nullable
	private BlockEntity entity;

	/** Remembers what is there now, and says whether that is another block than before, or the same one turned. */
	boolean look(ServerLevel level, BlockPos pos) {
		BlockState nowState = level.getBlockState(pos);
		BlockEntity nowEntity = level.getBlockEntity(pos);
		boolean changed = !nowState.equals(state) || nowEntity != entity;
		state = nowState;
		entity = nowEntity;
		return changed;
	}

	void forget() {
		state = null;
		entity = null;
	}

	/** Whether the remembered block still stands there, turned or not. */
	boolean stands(ServerLevel level, BlockPos pos) {
		return state != null && level.getBlockState(pos).is(state.getBlock()) && sameEntity(level, pos);
	}

	/** Whether nothing about it changed. */
	boolean isUntouched(ServerLevel level, BlockPos pos) {
		return level.getBlockState(pos).equals(state) && sameEntity(level, pos);
	}

	private boolean sameEntity(ServerLevel level, BlockPos pos) {
		return level.getBlockEntity(pos) == entity && (entity == null || !entity.isRemoved());
	}
}
