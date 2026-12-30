package com.fiw.synapse.farming;

import org.jetbrains.annotations.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.AttachedStemBlock;
import net.minecraft.world.level.block.BambooStalkBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.BonemealableBlock;
import net.minecraft.world.level.block.CactusBlock;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.DoublePlantBlock;
import net.minecraft.world.level.block.FarmlandBlock;
import net.minecraft.world.level.block.GrowingPlantHeadBlock;
import net.minecraft.world.level.block.KelpBlock;
import net.minecraft.world.level.block.KelpPlantBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.PitcherCropBlock;
import net.minecraft.world.level.block.SaplingBlock;
import net.minecraft.world.level.block.StemBlock;
import net.minecraft.world.level.block.SugarCaneBlock;
import net.minecraft.world.level.block.SweetBerryBushBlock;
import net.minecraft.world.level.block.VegetationBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.block.state.properties.Property;

/** Decides whether a block is a mature crop. Anything it does not recognise is left alone. */
final class CropRules {
	/** No crop is known to climb higher; it keeps one look at a plant cheap. */
	private static final int MAX_CLIMB = 16;
	private static final Direction[] SIDES = { Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST };

	enum Way {
		/** Right clicked, never broken: bushes. */
		PICK,
		/** Broken while the rest of the plant stays: tall plants and stems. */
		BREAK,
		/** Right clicked, and broken only if that does not pick it, while the rest of the plant stays. */
		TOP,
		/** Like {@link #TOP}, but it is the whole plant, so it can be planted again. */
		WHOLE
	}

	/** The block to take, which for tall plants is not the one looked at. */
	record Target(BlockPos pos, Way way) {
		/** The plane looks around with one position that moves; a target keeps its own. */
		Target {
			pos = pos.immutable();
		}

		/** A whole plant that is broken, so it can be planted again. */
		static Target whole(BlockPos pos) {
			return new Target(pos, Way.WHOLE);
		}
	}

	/** The crop at this block, or for plants that bear further up, the lowest ripe part above it. */
	@Nullable
	static Target find(ServerLevel level, BlockPos pos, BlockState state) {
		Target target = ripe(level, pos, state);
		if (target != null || !state.is(FarmingContent.BEARS_ABOVE)) {
			return target;
		}
		BlockPos.MutableBlockPos above = pos.mutable();
		for (int i = 0; i < MAX_CLIMB; i++) {
			if (!level.isLoaded(above.move(Direction.UP))) {
				return null;
			}
			BlockState next = level.getBlockState(above);
			target = ripe(level, above, next);
			if (target != null || !next.is(FarmingContent.BEARS_ABOVE)) {
				return target;
			}
		}
		return null;
	}

	@Nullable
	private static Target ripe(ServerLevel level, BlockPos pos, BlockState state) {
		if (state.isAir() || state.is(FarmingContent.DENIED)) {
			return null;
		}
		Block block = state.getBlock();
		CropOverride override = FarmingContent.cropOverride.apply(state);
		if (override != null) {
			return override.isMature(state) ? new Target(pos, override.pick() ? Way.PICK : Way.WHOLE) : null;
		}
		if (block instanceof CropBlock crop) {
			return ofCrop(level, pos, state, crop);
		}
		if (block instanceof PitcherCropBlock) {
			boolean mature = state.getValue(PitcherCropBlock.HALF) == DoubleBlockHalf.LOWER
					&& state.getValue(PitcherCropBlock.AGE) == PitcherCropBlock.MAX_AGE;
			return mature ? Target.whole(pos) : null;
		}
		if (block instanceof SweetBerryBushBlock) {
			return state.getValue(SweetBerryBushBlock.AGE) == SweetBerryBushBlock.MAX_AGE
					? new Target(pos, Way.PICK)
					: null;
		}
		if (state.hasProperty(BlockStateProperties.BERRIES)) {
			return state.getValue(BlockStateProperties.BERRIES) ? new Target(pos, Way.PICK) : null;
		}
		if (isColumn(block)) {
			return topOfColumn(level, pos, block);
		}
		if (isGourd(level, pos, state)) {
			return new Target(pos, Way.BREAK);
		}
		if (block == Blocks.TORCHFLOWER && level.getBlockState(pos.below()).getBlock() instanceof FarmlandBlock) {
			return Target.whole(pos);
		}
		if (!isMaxAgePlant(state)) {
			return null;
		}
		// The leaves of a tree that bears fruit are not the fruit.
		return block instanceof LeavesBlock ? new Target(pos, Way.PICK) : Target.whole(pos);
	}

	/** Crops of one block, and those that grow a second one on top. */
	@Nullable
	private static Target ofCrop(ServerLevel level, BlockPos pos, BlockState state, CropBlock crop) {
		boolean ripe = crop.isMaxAge(state);
		Boolean upper = isUpperHalf(state);
		if (upper != null) {
			BlockPos rootPos = upper ? pos.below() : pos;
			BlockState root = level.getBlockState(rootPos);
			if (!ripe || !root.is(crop)) {
				return ripe ? new Target(pos, Way.TOP) : null;
			}
			if (!root.isRandomlyTicking()) {
				return Target.whole(rootPos);
			}
			// A root that goes on growing makes a new top, such as hemp's.
			return upper || level.getBlockState(pos.above()).is(crop) ? new Target(rootPos.above(), Way.TOP) : null;
		}
		BlockState above = level.getBlockState(pos.above());
		if (ripe && above.is(crop) && !state.is(FarmingContent.BEARS_ABOVE)) {
			// The top would fall with it, so it goes first, once it is ripe.
			return crop.isMaxAge(above) ? new Target(pos.above(), Way.TOP) : null;
		}
		return ripe ? Target.whole(pos) : null;
	}

	/** Null for a plant that is not made of a root and a top. */
	@Nullable
	private static Boolean isUpperHalf(BlockState state) {
		if (state.hasProperty(BlockStateProperties.DOUBLE_BLOCK_HALF)) {
			return state.getValue(BlockStateProperties.DOUBLE_BLOCK_HALF) == DoubleBlockHalf.UPPER;
		}
		// Hemp of older versions of Immersive Engineering.
		return state.getBlock().getStateDefinition().getProperty("top") instanceof BooleanProperty top
				? state.getValue(top)
				: null;
	}

	/** Whether this is a plant that is or will be ready one day, for telling the player before it is. */
	static boolean isCrop(BlockState state) {
		if (state.is(FarmingContent.BEARS_ABOVE)) {
			return true;
		}
		if (state.is(FarmingContent.DENIED)) {
			return false;
		}
		Block block = state.getBlock();
		return FarmingContent.cropOverride.apply(state) != null || block instanceof CropBlock
				|| block instanceof PitcherCropBlock || block instanceof SweetBerryBushBlock
				|| state.hasProperty(BlockStateProperties.BERRIES) || isColumn(block) || age(state) != null;
	}

	private static boolean isColumn(Block block) {
		return block instanceof SugarCaneBlock || block instanceof CactusBlock || block instanceof BambooStalkBlock
				|| block instanceof KelpBlock || block instanceof KelpPlantBlock;
	}

	private static boolean sameColumn(Block base, Block other) {
		boolean kelp = base instanceof KelpBlock || base instanceof KelpPlantBlock;
		return kelp ? other instanceof KelpBlock || other instanceof KelpPlantBlock : base == other;
	}

	/** Tall plants are cut from the top, one block at a time, and the base always stays. */
	@Nullable
	private static Target topOfColumn(ServerLevel level, BlockPos pos, Block block) {
		BlockPos top = pos;
		while (top.getY() < level.getMaxY()) {
			BlockPos next = top.above();
			if (!level.isLoaded(next) || !sameColumn(block, level.getBlockState(next).getBlock())) {
				break;
			}
			top = next;
		}
		BlockPos above = top.above();
		if (level.isLoaded(above) && sameColumn(block, level.getBlockState(above).getBlock())) {
			return null;
		}
		if (level.isLoaded(above) && isFlower(block, level.getBlockState(above))) {
			return new Target(above, Way.BREAK);
		}
		return sameColumn(block, level.getBlockState(top.below()).getBlock()) ? new Target(top, Way.BREAK) : null;
	}

	/** A cactus with a flower on it never grows again. */
	private static boolean isFlower(Block block, BlockState above) {
		return block instanceof CactusBlock && above.is(Blocks.CACTUS_FLOWER) && !above.is(FarmingContent.DENIED);
	}

	/** A fruit is only a crop while a matching stem is attached to it, so placed blocks stay. */
	private static boolean isGourd(ServerLevel level, BlockPos pos, BlockState fruitState) {
		BlockPos.MutableBlockPos neighbour = new BlockPos.MutableBlockPos();
		for (Direction side : SIDES) {
			neighbour.setWithOffset(pos, side);
			if (level.isLoaded(neighbour)) {
				BlockState stem = level.getBlockState(neighbour);
				if (stem.getBlock() instanceof AttachedStemBlock
						&& stem.getValue(AttachedStemBlock.FACING) == side.getOpposite()
						&& stem.updateShape(level, level, neighbour.immutable(), side.getOpposite(), pos, fruitState,
								level.getRandom()).is(stem.getBlock())) {
					return true;
				}
			}
		}
		return false;
	}

	/** Other plants with an {@code age} property, such as nether wart and cocoa, at its maximum. */
	private static boolean isMaxAgePlant(BlockState state) {
		IntegerProperty age = age(state);
		return age != null && state.getValue(age).equals(age.getPossibleValues().getLast());
	}

	@Nullable
	private static IntegerProperty age(BlockState state) {
		Block block = state.getBlock();
		if (!(block instanceof VegetationBlock || block instanceof BonemealableBlock)
				|| block instanceof StemBlock || block instanceof SaplingBlock
				|| block instanceof GrowingPlantHeadBlock || block instanceof AttachedStemBlock) {
			return null;
		}
		if (block instanceof DoublePlantBlock && state.getValue(DoublePlantBlock.HALF) == DoubleBlockHalf.UPPER) {
			return null;
		}
		for (Property<?> property : state.getProperties()) {
			if (property instanceof IntegerProperty age && age.getName().equals("age")) {
				return age;
			}
		}
		return null;
	}

	private CropRules() {
	}
}
