package com.fiw.synapse.plush;

import java.util.Map;

import com.mojang.serialization.MapCodec;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** A small decorative figure of Fi3w0 that looks in eight directions. Right-clicking gives a squeak, a chime and a burst of pixels. */
public final class Fi3w0PlushBlock extends HorizontalDirectionalBlock {
	public static final MapCodec<Fi3w0PlushBlock> CODEC = simpleCodec(Fi3w0PlushBlock::new);
	/** Sent as a block event, which needs nothing registered: a client without it just shows no pixels. */
	private static final int BURST = 1;
	/** Turned 45 degrees clockwise from {@link #FACING}, seen from above. */
	public static final BooleanProperty DIAGONAL = BooleanProperty.create("diagonal");
	private static final Map<Direction, VoxelShape> SHAPES = Map.of(
			Direction.NORTH, Block.box(3.5, 0.0, 2.0, 12.5, 14.5, 13.0),
			Direction.EAST, Block.box(3.0, 0.0, 3.5, 14.0, 14.5, 12.5),
			Direction.SOUTH, Block.box(3.5, 0.0, 3.0, 12.5, 14.5, 14.0),
			Direction.WEST, Block.box(2.0, 0.0, 3.5, 13.0, 14.5, 12.5));
	private static final VoxelShape DIAGONAL_SHAPE = Block.box(2.5, 0.0, 2.5, 13.5, 14.5, 13.5);

	public Fi3w0PlushBlock(Properties properties) {
		super(properties);
		registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(DIAGONAL, false));
	}

	@Override
	protected MapCodec<Fi3w0PlushBlock> codec() {
		return CODEC;
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(FACING, DIAGONAL);
	}

	@Override
	public BlockState getStateForPlacement(BlockPlaceContext context) {
		// Eighths of a turn from south, looking back at the player.
		int turn = Math.floorMod(Math.round((context.getRotation() + 180) / 45), 8);
		return defaultBlockState().setValue(FACING, Direction.from2DDataValue(turn / 2))
				.setValue(DIAGONAL, turn % 2 == 1);
	}

	@Override
	protected BlockState mirror(BlockState state, Mirror mirror) {
		Direction mirrored = mirror.mirror(state.getValue(FACING));
		// Clockwise of the old direction is the other side of the new one.
		return state.setValue(FACING, state.getValue(DIAGONAL) && mirror != Mirror.NONE
				? mirrored.getCounterClockWise() : mirrored);
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return state.getValue(DIAGONAL) ? DIAGONAL_SHAPE : SHAPES.get(state.getValue(FACING));
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player,
			BlockHitResult hit) {
		if (level instanceof ServerLevel serverLevel) {
			float pitch = 1.4F + level.getRandom().nextFloat() * 0.35F;
			serverLevel.playSound(null, pos, SoundEvents.WOOL_STEP, SoundSource.BLOCKS, 0.7F, pitch);
			serverLevel.playSound(null, pos, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 0.5F, pitch);
			serverLevel.blockEvent(pos, this, BURST, 0);
		}
		return InteractionResult.SUCCESS;
	}

	@Override
	protected boolean triggerEvent(BlockState state, Level level, BlockPos pos, int id, int data) {
		if (id != BURST) {
			return false;
		}
		if (level.isClientSide()) {
			PlushContent.burst.accept(level, pos);
		}
		return true;
	}
}
