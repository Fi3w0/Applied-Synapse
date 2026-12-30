package com.fiw.synapse.neoforge.gametest;

import com.fiw.synapse.AppliedSynapse;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.resources.ResourceKey;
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

import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.registries.RegisterEvent;

/** A bush as some mods write them: a right click puts the fruit in the player's inventory, not on the ground. */
@EventBusSubscriber(modid = AppliedSynapse.MOD_ID, bus = EventBusSubscriber.Bus.MOD)
final class HandingBush extends Block {
	static final int FRUIT = 2;
	static HandingBush block;

	private HandingBush(Properties properties) {
		super(properties);
	}

	@SubscribeEvent
	static void register(RegisterEvent event) {
		ResourceLocation id = ResourceLocation.fromNamespaceAndPath("synapse_gametest", "handing_bush");
		event.register(Registries.BLOCK, id, () -> block = new HandingBush(
				BlockBehaviour.Properties.of()));
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(BlockStateProperties.BERRIES);
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player,
			BlockHitResult hit) {
		player.getInventory().add(new ItemStack(Items.APPLE, FRUIT));
		level.setBlockAndUpdate(pos, state.setValue(BlockStateProperties.BERRIES, false));
		return InteractionResult.SUCCESS;
	}
}
