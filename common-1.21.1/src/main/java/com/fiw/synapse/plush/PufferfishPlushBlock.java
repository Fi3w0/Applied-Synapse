package com.fiw.synapse.plush;

import java.util.Map;

import com.fiw.synapse.milestone.Milestone;

import com.mojang.serialization.MapCodec;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * A decorative pufferfish plush. Right-clicking puffs it up, and after a few seconds it
 * deflates back to its small resting shape.
 */
public final class PufferfishPlushBlock extends HorizontalDirectionalBlock {
	public static final MapCodec<PufferfishPlushBlock> CODEC = simpleCodec(PufferfishPlushBlock::new);
	public static final BooleanProperty PUFFED = BooleanProperty.create("puffed");
	/** How long the plush stays puffed before deflating (3 seconds). */
	public static final int PUFF_TICKS = 60;

	// Outlines drawn facing north and turned with FACING: the body and the flat tail.
	private static final Map<Direction, VoxelShape> SMALL_SHAPES = rotateHorizontal(Shapes.or(
			Block.box(4.0, 0.0, 3.0, 12.0, 5.0, 12.0),
			Block.box(7.5, 1.0, 12.0, 8.5, 5.0, 16.0)));
	private static final Map<Direction, VoxelShape> PUFFED_SHAPES = rotateHorizontal(Shapes.or(
			Block.box(2.0, 0.0, 2.0, 14.0, 10.0, 12.0),
			Block.box(7.5, 3.0, 12.0, 8.5, 7.0, 16.0)));

	private static Map<Direction, VoxelShape> rotateHorizontal(VoxelShape north) {
		var shapes = new java.util.EnumMap<Direction, VoxelShape>(Direction.class);
		var facing = Direction.NORTH;
		var current = north;
		for (int turn = 0; turn < 4; turn++) {
			shapes.put(facing, current);
			facing = facing.getClockWise();
			VoxelShape rotated = Shapes.empty();
			for (var box : current.toAabbs()) {
				rotated = Shapes.or(rotated, Shapes.box(1 - box.maxZ, box.minY, box.minX,
						1 - box.minZ, box.maxY, box.maxX));
			}
			current = rotated;
		}
		return shapes;
	}

	public PufferfishPlushBlock(Properties properties) {
		super(properties);
		registerDefaultState(stateDefinition.any()
				.setValue(FACING, Direction.NORTH)
				.setValue(PUFFED, false));
	}

	@Override
	protected MapCodec<PufferfishPlushBlock> codec() {
		return CODEC;
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(FACING, PUFFED);
	}

	@Override
	public BlockState getStateForPlacement(BlockPlaceContext context) {
		return defaultBlockState()
				.setValue(FACING, context.getHorizontalDirection().getOpposite())
				.setValue(PUFFED, false);
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return (state.getValue(PUFFED) ? PUFFED_SHAPES : SMALL_SHAPES).get(state.getValue(FACING));
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player,
			BlockHitResult hit) {
		if (level instanceof ServerLevel serverLevel) {
			boolean alreadyPuffed = state.getValue(PUFFED);
			if (!alreadyPuffed) {
				serverLevel.setBlock(pos, state.setValue(PUFFED, true), Block.UPDATE_ALL);
			}
			float pitch = alreadyPuffed ? 1.35F : 1.1F;
			serverLevel.playSound(null, pos, SoundEvents.PUFFER_FISH_BLOW_UP, SoundSource.BLOCKS, 0.7F, pitch);
			serverLevel.sendParticles(ParticleTypes.CLOUD, pos.getX() + 0.5, pos.getY() + 0.45, pos.getZ() + 0.5,
					4, 0.2, 0.15, 0.2, 0.02);
			serverLevel.scheduleTick(pos, this, PUFF_TICKS);
			Milestone.PUFFERFISH.reach(player);
		}
		return InteractionResult.SUCCESS;
	}

	@Override
	protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
		if (state.getValue(PUFFED)) {
			level.setBlock(pos, state.setValue(PUFFED, false), Block.UPDATE_ALL);
			level.playSound(null, pos, SoundEvents.PUFFER_FISH_BLOW_OUT, SoundSource.BLOCKS, 0.65F, 1.15F);
		}
	}
}
