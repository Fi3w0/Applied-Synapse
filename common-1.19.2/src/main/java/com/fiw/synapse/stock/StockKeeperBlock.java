package com.fiw.synapse.stock;

import org.jetbrains.annotations.Nullable;

import com.fiw.synapse.machine.MachineBlock;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

public final class StockKeeperBlock extends MachineBlock {
	public StockKeeperBlock(Properties properties) {
		super(properties);
	}

	@Override
	public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
		return new StockKeeperBlockEntity(pos, state);
	}

	@Override
	public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer,
			ItemStack stack) {
		super.setPlacedBy(level, pos, state, placer, stack);
		if (!level.isClientSide() && level.getBlockEntity(pos) instanceof StockKeeperBlockEntity keeper) {
			keeper.readContentsFromItem(stack);
		}
	}

	@Override
	public void onRemove(BlockState state, Level level, BlockPos pos, BlockState next, boolean moving) {
		if (!state.is(next.getBlock()) && !level.isClientSide()
				&& level.getBlockEntity(pos) instanceof StockKeeperBlockEntity keeper) {
			keeper.dropCards(pos);
		}
		super.onRemove(state, level, pos, next, moving);
	}

	/** Creative players get no drops, but like a shulker box a keeper with something inside still comes out. */
	@Override
	public void playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
		if (!level.isClientSide() && player.isCreative()
				&& level.getBlockEntity(pos) instanceof StockKeeperBlockEntity keeper) {
			ItemStack kept = new ItemStack(this);
			if (keeper.writeContentsToItem(kept)) {
				if (keeper.hasCustomName()) {
					kept.setHoverName(keeper.getCustomName());
				}
				popResource(level, pos, kept);
			}
		}
		super.playerWillDestroy(level, pos, state, player);
	}
}
