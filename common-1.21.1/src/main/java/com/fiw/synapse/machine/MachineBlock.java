package com.fiw.synapse.machine;

import net.minecraft.world.ItemInteractionResult;
import org.jetbrains.annotations.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;

import appeng.api.implementations.items.IMemoryCard;

/** A network block whose lamps and moving parts run while it has power and a channel. */
public abstract class MachineBlock extends BaseEntityBlock {
	public static final BooleanProperty POWERED = BlockStateProperties.POWERED;

	protected MachineBlock(Properties properties) {
		super(properties);
		registerDefaultState(stateDefinition.any().setValue(POWERED, false));
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(POWERED);
	}

	@Override
	protected RenderShape getRenderShape(BlockState state) {
		return RenderShape.MODEL;
	}

	/** The player who places it owns the node, as with every AE2 device. */
	@Override
	public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer,
			ItemStack stack) {
		super.setPlacedBy(level, pos, state, placer, stack);
		if (placer instanceof Player player && level.getBlockEntity(pos) instanceof NetworkBlockEntity machine) {
			machine.node().setOwningPlayer(player);
		}
	}

	/** AE2's Memory Card copies and pastes the settings of a machine that has some. */
	@Override
	protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
			InteractionHand hand, BlockHitResult hit) {
		if (!(stack.getItem() instanceof IMemoryCard card)
				|| !(level.getBlockEntity(pos) instanceof MemoryCards.Source machine)) {
			return super.useItemOn(stack, state, level, pos, player, hand, hit);
		}
		if (!level.isClientSide()) {
			MemoryCards.use(stack, card, player, machine, getName());
		}
		return ItemInteractionResult.SUCCESS;
	}

	/** Opens the machine's own screen, when it has one. */
	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player,
			BlockHitResult hit) {
		if (!level.isClientSide() && level.getBlockEntity(pos) instanceof MenuProvider menu) {
			player.openMenu(menu);
		}
		return InteractionResult.SUCCESS;
	}

	/** Light given off by the lamps. */
	public static int light(BlockState state) {
		return state.getValue(POWERED) ? 7 : 0;
	}

	/**
	 * Shows whether the machine runs. Only the look changes, so neighbours are not told. They must not be: while
	 * AE2's Spatial IO lifts a network, a neighbour may stand there without its block entity, and would make a new one.
	 */
	public static void showPowered(BlockEntity machine, boolean powered) {
		var level = machine.getLevel();
		if (level == null || level.isClientSide() || machine.isRemoved() || !level.isLoaded(machine.getBlockPos())) {
			return;
		}
		BlockState state = level.getBlockState(machine.getBlockPos());
		if (state.getBlock() instanceof MachineBlock && state.getValue(POWERED) != powered) {
			level.setBlock(machine.getBlockPos(), state.setValue(POWERED, powered),
					Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
		}
	}
}
