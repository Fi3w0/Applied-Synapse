package com.fiw.synapse.pylon;

import com.fiw.synapse.machine.MachineBlock;
import com.mojang.serialization.MapCodec;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** The Charging Pylon: a network block that charges the AE2 items of players close by. */
public final class ChargingPylonBlock extends MachineBlock {
	public static final MapCodec<ChargingPylonBlock> CODEC = simpleCodec(ChargingPylonBlock::new);

	/** Base, coils and head. */
	private static final VoxelShape SHAPE = Shapes.or(Block.box(1, 0, 1, 15, 3, 15),
			Block.box(4, 3, 4, 12, 13, 12),
			Block.box(2, 13, 2, 14, 16, 14));

	public ChargingPylonBlock(Properties properties) {
		super(properties);
	}

	@Override
	protected MapCodec<ChargingPylonBlock> codec() {
		return CODEC;
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return SHAPE;
	}

	@Override
	public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
		return new ChargingPylonBlockEntity(pos, state);
	}

	/** A click tells whether the pylon is online and how far it reaches. */
	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player,
			BlockHitResult hit) {
		if (!level.isClientSide() && level.getBlockEntity(pos) instanceof ChargingPylonBlockEntity pylon) {
			String key = pylon.node().isActive() ? "online" : "offline";
			player.displayClientMessage(Component.translatable("block.applied_synapse.charging_pylon." + key,
					pylon.getDisplayName(), PylonContent.settings.get().range()), true);
		}
		return InteractionResult.SUCCESS;
	}
}
