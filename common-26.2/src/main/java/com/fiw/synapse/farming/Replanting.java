package com.fiw.synapse.farming;

import org.jetbrains.annotations.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.VegetationBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

/** What the Replant Module puts back after a crop is taken: the young plant and the seed it costs. */
record Replanting(Item seed, BlockState planted) {
	/**
	 * Null when the block has no seed that grows it again, such as a melon or a modded oddity. The seed
	 * may plant another block that grows into this one, such as a mushroom colony.
	 */
	@Nullable
	static Replanting of(ServerLevel level, BlockPos pos, BlockState state) {
		if (state.is(Blocks.TORCHFLOWER)) {
			return new Replanting(Items.TORCHFLOWER_SEEDS, Blocks.TORCHFLOWER_CROP.defaultBlockState());
		}
		if (state.is(Blocks.PITCHER_CROP)) {
			return new Replanting(Items.PITCHER_POD, Blocks.PITCHER_CROP.defaultBlockState());
		}
		Item seed = state.getCloneItemStack(level, pos, false).getItem();
		if (!(seed instanceof BlockItem item)
				|| item.getBlock() != state.getBlock() && !(item.getBlock() instanceof VegetationBlock)) {
			return null;
		}
		BlockState young = item.getBlock().defaultBlockState();
		// Cocoa keeps hanging on the same side of its log.
		if (state.hasProperty(BlockStateProperties.HORIZONTAL_FACING)
				&& young.hasProperty(BlockStateProperties.HORIZONTAL_FACING)) {
			young = young.setValue(BlockStateProperties.HORIZONTAL_FACING,
					state.getValue(BlockStateProperties.HORIZONTAL_FACING));
		}
		if (state.hasProperty(BlockStateProperties.WATERLOGGED) && young.hasProperty(BlockStateProperties.WATERLOGGED)) {
			young = young.setValue(BlockStateProperties.WATERLOGGED, state.getValue(BlockStateProperties.WATERLOGGED));
		}
		return new Replanting(seed, young);
	}
}
