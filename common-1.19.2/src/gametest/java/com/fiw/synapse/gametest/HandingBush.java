package com.fiw.synapse.gametest;

import net.minecraft.world.level.material.Material;
import java.util.function.BiConsumer;
import net.minecraft.world.InteractionHand;

import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.BlockHitResult;

/** A bush as some mods write them: a right click puts the fruit in the player's inventory, not on the ground. */
final class HandingBush extends Block {
	static final int FRUIT = 2;
	static HandingBush block;

	private HandingBush(Properties properties) {
		super(properties);
	}

	static void register(BiConsumer<ResourceLocation, Block> registry) {
		ResourceLocation id = new ResourceLocation("synapse_gametest", "handing_bush");
		registry.accept(id, block = new HandingBush(BlockBehaviour.Properties.of(Material.PLANT)));
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(BlockStateProperties.BERRIES);
	}

	@Override
	public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player,
			InteractionHand hand, BlockHitResult hit) {
		player.getInventory().add(new ItemStack(Items.APPLE, FRUIT));
		level.setBlockAndUpdate(pos, state.setValue(BlockStateProperties.BERRIES, false));
		return InteractionResult.SUCCESS;
	}
}
