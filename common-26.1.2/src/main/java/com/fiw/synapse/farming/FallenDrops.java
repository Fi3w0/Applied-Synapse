package com.fiw.synapse.farming;

import com.fiw.synapse.core.HarvestSettings;

import com.fiw.synapse.mixin.ItemEntityAccessor;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.phys.AABB;

/** Leaves that decay before they are felled drop saplings and apples on the ground; this finds them. */
final class FallenDrops {
	private static final int INTERVAL = 20;
	private static final int MOST_AT_ONCE = 16;
	/** From this far under the plane's level, where the ground may be lower, to on top of what stands around it. */
	private static final int BELOW = 2;
	private static final int ABOVE = 3;

	private long next;

	/** Whether it is time to look again. */
	boolean due(long now) {
		// Also after the clock was set back.
		if (now < next && next - now <= INTERVAL) {
			return false;
		}
		next = now + INTERVAL;
		return true;
	}

	static void collect(ServerLevel level, BlockPos front, Direction side, int radius, HarvestSettings settings,
			BlockTaker taker) {
		// Sideways the harvest area starts at the plane and reaches forward.
		BlockPos center = side.getAxis().isHorizontal() ? front.relative(side, radius) : front;
		int reach = radius + settings.dropRadius();
		AABB around = new AABB(center).inflate(reach, 0, reach).expandTowards(0, ABOVE, 0).expandTowards(0, -BELOW, 0);
		int taken = 0;
		for (ItemEntity drop : level.getEntitiesOfClass(ItemEntity.class, around, FallenDrops::fellFromATree)) {
			taker.pickUp(drop);
			if (++taken == MOST_AT_ONCE) {
				return;
			}
		}
	}

	/** Not what a player threw there, who may have left since, and not what is kept for one. */
	private static boolean fellFromATree(ItemEntity drop) {
		return drop.isAlive() && !drop.hasPickUpDelay() && drop.getItem().is(FarmingContent.TREE_DROPS)
				&& ((ItemEntityAccessor) drop).synapse$thrower() == null
				&& ((ItemEntityAccessor) drop).synapse$target() == null;
	}
}
