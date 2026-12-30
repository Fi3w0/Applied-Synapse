package com.fiw.synapse.stock;

import com.fiw.synapse.machine.MachineBlock;
import com.mojang.serialization.MapCodec;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

public final class StockKeeperBlock extends MachineBlock {
	public static final MapCodec<StockKeeperBlock> CODEC = simpleCodec(StockKeeperBlock::new);

	public StockKeeperBlock(Properties properties) {
		super(properties);
	}

	@Override
	protected MapCodec<StockKeeperBlock> codec() {
		return CODEC;
	}

	@Override
	public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
		return new StockKeeperBlockEntity(pos, state);
	}

	@Override
	protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState next, boolean moving) {
		if (!state.is(next.getBlock()) && !level.isClientSide()
				&& level.getBlockEntity(pos) instanceof StockKeeperBlockEntity keeper) {
			keeper.dropCards(pos);
		}
		super.onRemove(state, level, pos, next, moving);
	}

	/** Creative players get no drops, but like a shulker box a keeper with something inside still comes out. */
	@Override
	public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
		if (!level.isClientSide() && player.isCreative()
				&& level.getBlockEntity(pos) instanceof StockKeeperBlockEntity keeper) {
			var components = keeper.collectComponents();
			if (components.has(StockContent.storedContents.get())) {
				ItemStack kept = new ItemStack(this);
				kept.applyComponents(components);
				popResource(level, pos, kept);
			}
		}
		return super.playerWillDestroy(level, pos, state, player);
	}
}
