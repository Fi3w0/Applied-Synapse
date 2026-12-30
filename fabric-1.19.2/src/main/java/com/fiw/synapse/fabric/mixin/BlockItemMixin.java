package com.fiw.synapse.fabric.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import com.fiw.synapse.fabric.Placing;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/** Takes a block back that its player may not place here, before the item is used up. */
@Mixin(BlockItem.class)
abstract class BlockItemMixin {
	@WrapOperation(method = "place", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/item/BlockItem;placeBlock(Lnet/minecraft/world/item/context/BlockPlaceContext;Lnet/minecraft/world/level/block/state/BlockState;)Z"))
	private boolean synapse$mayStay(BlockItem item, BlockPlaceContext context, BlockState state, Operation<Boolean> place) {
		var level = context.getLevel();
		var pos = context.getClickedPos();
		BlockState before = level.getBlockState(pos);
		if (!place.call(item, context, state)) {
			return false;
		}
		if (!(context.getPlayer() instanceof ServerPlayer player) || Placing.mayStay(player, pos)) {
			return true;
		}
		level.setBlock(pos, before, Block.UPDATE_ALL | Block.UPDATE_SUPPRESS_DROPS);
		// The client has already used the item up.
		player.containerMenu.sendAllDataToRemote();
		return false;
	}
}
