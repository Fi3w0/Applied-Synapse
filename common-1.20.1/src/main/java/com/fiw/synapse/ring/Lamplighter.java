package com.fiw.synapse.ring;

import java.util.function.BiPredicate;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

import appeng.api.stacks.AEItemKey;

/**
 * Lamplighter card: puts a torch from the network at the player's feet where no lamp shines and the sky
 * is covered. It is placed by the player, so claims and adventure mode apply. Sneaking holds it back.
 */
public final class Lamplighter {
	/** With this much light from the sky it is a wood or a porch, not a cave. */
	private static final int OPEN_SKY = 8;

	/** Set by the loader when a claim mod is asked before an item is used on a block, not by the item itself. */
	public static BiPredicate<Player, UseOnContext> allowed = (player, use) -> true;

	private Lamplighter() {
	}

	static boolean needed(Player player) {
		if (!player.onGround() || player.isShiftKeyDown() || player.isPassenger()) {
			return false;
		}
		Level level = player.level();
		BlockPos pos = player.blockPosition();
		return level.getBlockState(pos).isAir() && level.getBrightness(LightLayer.BLOCK, pos) == 0
				&& level.getBrightness(LightLayer.SKY, pos) < OPEN_SKY
				&& Blocks.TORCH.defaultBlockState().canSurvive(level, pos) && level.mayInteract(player, pos);
	}

	/** Returns whether a torch was placed. */
	static boolean light(RingNetwork network, double energyEach) {
		if (!MeRingItem.canUse(network.ring().stack(), energyEach)
				|| network.take(AEItemKey.of(Items.TORCH), 1, 0) != 1) {
			return false;
		}
		Player player = network.player();
		BlockPos floor = player.blockPosition().below();
		ItemStack torch = new ItemStack(Items.TORCH);
		var use = new UseOnContext(player.level(), player, InteractionHand.MAIN_HAND, torch,
				new BlockHitResult(Vec3.upFromBottomCenterOf(floor, 1), Direction.UP, floor, false));
		if (allowed.test(player, use)) {
			torch.useOn(use);
		}
		boolean placed = player.level().getBlockState(floor.above()).is(Blocks.TORCH)
				|| player.level().getBlockState(floor.above()).is(Blocks.WALL_TORCH);
		if (!placed) {
			// Someone else's land: the torch goes back and costs nothing.
			Leftovers.store(network, new ItemStack(Items.TORCH));
			return false;
		}
		MeRingItem.use(network.ring().stack(), energyEach);
		network.fired();
		return true;
	}
}
