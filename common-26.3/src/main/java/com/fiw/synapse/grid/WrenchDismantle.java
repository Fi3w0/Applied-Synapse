package com.fiw.synapse.grid;

import java.util.ArrayList;
import java.util.List;

import com.fiw.synapse.machine.NetworkBlockEntity;
import com.fiw.synapse.security.GuardRules;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Prediction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

import appeng.api.upgrades.IUpgradeInventory;
import appeng.api.upgrades.IUpgradeableObject;
import appeng.api.util.DimensionalBlockPos;
import appeng.util.InteractionUtil;
import appeng.util.Platform;

/**
 * Sneak and right-click with a wrench takes one of our network blocks down into the inventory;
 * without sneaking it turns a block that has a front.
 * AE2 does this for block entities built on its own base class, which ours are not. Cable
 * parts need nothing here: AE2 handles every part on its cables.
 */
public final class WrenchDismantle {
	private WrenchDismantle() {
	}

	/** Turns or dismantles the block and returns what the click did, or PASS when it is none of our business. */
	public static InteractionResult use(Player player, Level level, InteractionHand hand, BlockPos pos) {
		ItemStack wrench = player.getItemInHand(hand);
		if (hand != InteractionHand.MAIN_HAND || player.isSpectator() || !isOurs(level, pos)) {
			return InteractionResult.PASS;
		}
		boolean turn = !InteractionUtil.isInAlternateUseMode(player);
		if (turn ? !InteractionUtil.canWrenchRotate(wrench)
				|| !level.getBlockState(pos).hasProperty(BlockStateProperties.HORIZONTAL_FACING)
				: !InteractionUtil.canWrenchDisassemble(wrench)) {
			return InteractionResult.PASS;
		}
		if (!(level instanceof ServerLevel server)) {
			// The server decides; the client only stops the block's own screen from opening.
			return InteractionResult.SUCCESS;
		}
		if (!Platform.hasPermissions(new DimensionalBlockPos(level, pos), player)) {
			return InteractionResult.FAIL;
		}
		if (!GuardRules.mayBreak(player, level, pos)) {
			player.sendOverlayMessage(GuardRules.denied(GuardRules.guardAt(level, pos)));
			return InteractionResult.FAIL;
		}
		var state = level.getBlockState(pos);
		if (turn) {
			level.setBlockAndUpdate(pos, state.rotate(level, pos, Rotation.CLOCKWISE_90));
			return InteractionResult.SUCCESS;
		}
		// The same drops as breaking it, so what a Stock Keeper holds stays on its item.
		var entity = level.getBlockEntity(pos);
		List<ItemStack> drops = new ArrayList<>(Block.getDrops(state, server, pos, entity, player, wrench));
		if (entity instanceof IUpgradeableObject upgraded) {
			IUpgradeInventory upgrades = upgraded.getUpgrades();
			for (int slot = 0; slot < upgrades.size(); slot++) {
				ItemStack card = upgrades.getStackInSlot(slot);
				if (!card.isEmpty()) {
					drops.add(card.copy());
					upgrades.setItemDirect(slot, ItemStack.EMPTY);
				}
			}
		}
		level.removeBlock(pos, false);
		// After the removal: a Stock Keeper still there would drop itself again for a creative player.
		state.getBlock().playerWillDestroy(level, pos, state, player);
		state.getBlock().destroy(level, pos, state);
		drops.forEach(drop -> player.getInventory().placeItemBackInInventory(drop, Prediction.SERVER_ONLY));
		level.playSound(null, pos, SoundEvents.ITEM_FRAME_REMOVE_ITEM, SoundSource.BLOCKS, 0.7F, 1.0F);
		return InteractionResult.SUCCESS;
	}

	private static boolean isOurs(Level level, BlockPos pos) {
		return level.getBlockEntity(pos) instanceof NetworkBlockEntity;
	}
}
