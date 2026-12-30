package com.fiw.synapse.security;

import com.fiw.synapse.machine.MachineBlock;
import com.mojang.serialization.MapCodec;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

public final class SecurityStationBlock extends MachineBlock {
	public static final MapCodec<SecurityStationBlock> CODEC = simpleCodec(SecurityStationBlock::new);

	/** The console without the card that floats over it. */
	private static final VoxelShape SHAPE = Shapes.or(Block.box(0, 0, 0, 16, 4, 16),
			Block.box(2, 4, 2, 14, 9, 14),
			Block.box(1, 9, 1, 15, 11, 15));

	public SecurityStationBlock(Properties properties) {
		super(properties);
	}

	@Override
	protected MapCodec<SecurityStationBlock> codec() {
		return CODEC;
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return SHAPE;
	}

	@Override
	public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
		return new SecurityStationBlockEntity(pos, state);
	}

	@Override
	public void setPlacedBy(Level level, BlockPos pos, BlockState state, LivingEntity placer, ItemStack stack) {
		super.setPlacedBy(level, pos, state, placer, stack);
		if (!level.isClientSide() && placer instanceof Player player
				&& !SecurityContent.isMachinePlacer.test(player)
				&& level.getBlockEntity(pos) instanceof SecurityStationBlockEntity station) {
			station.placedBy(player);
		}
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player,
			BlockHitResult hit) {
		if (!level.isClientSide() && level.getBlockEntity(pos) instanceof SecurityStationBlockEntity station) {
			if (station.trust() == null) {
				player.displayClientMessage(Component.translatable("message.applied_synapse.security.no_owner"), true);
			} else if (station.mayManage(player)) {
				player.openMenu(station);
			} else {
				player.displayClientMessage(Component.translatable("message.applied_synapse.security.not_owner",
						station.trust().ownerName()), true);
			}
		}
		return InteractionResult.SUCCESS;
	}
}
