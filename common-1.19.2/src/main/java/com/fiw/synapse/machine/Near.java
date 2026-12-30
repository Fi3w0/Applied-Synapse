package com.fiw.synapse.machine;

import java.util.function.ToDoubleFunction;

import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.Vec3;

/** Whether a player stands close enough to a block to keep its screen open. */
public final class Near {
	private static final double REACH = 8;
	/** How much further than an arm reaches a screen stays open. */
	private static final double SPARE = 4;
	/** How far this player reaches. The loader fills it in where other mods can lengthen the arm. */
	public static ToDoubleFunction<Player> arm = player -> 0;

	public static boolean to(BlockEntity block, Player player) {
		double reach = Math.max(REACH, arm.applyAsDouble(player) + SPARE);
		return block.getLevel() != null && block.getLevel().getBlockEntity(block.getBlockPos()) == block
				&& player.distanceToSqr(Vec3.atCenterOf(block.getBlockPos())) <= reach * reach;
	}

	private Near() {
	}
}
