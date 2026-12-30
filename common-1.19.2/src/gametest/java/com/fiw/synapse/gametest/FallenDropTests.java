package com.fiw.synapse.gametest;

import com.fiw.synapse.farming.FarmingContent;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;

/** The Tree Feller picks up what decaying leaves dropped around its trees, and nothing else. */
final class FallenDropTests {
	private static final BlockPos CABLE = new BlockPos(1, 2, 2);

	static void picksUpWhatFellFromTrees(GameTestHelper helper) {
		FarmingTestRig rig = new FarmingTestRig(helper, CABLE, Direction.EAST, true);
		ItemEntity sapling = drop(helper, Items.OAK_SAPLING, 3, 4);
		ItemEntity apple = drop(helper, Items.APPLE, 2, 2);
		ItemEntity diamond = drop(helper, Items.DIAMOND, 3, 3);
		ItemEntity thrown = drop(helper, Items.OAK_SAPLING, 4, 2);
		thrown.setThrower(TestCompat.player(helper, GameType.SURVIVAL).getUUID());
		ItemEntity far = drop(helper, Items.APPLE, 2, 9);
		helper.startSequence()
				.thenIdle(StockKeeperTests.BOOT_TICKS)
				.thenExecute(() -> rig.install(FarmingContent.treeFellerModule.get(), 1))
				.thenWaitUntil(() -> rig.check(!sapling.isAlive() && !apple.isAlive(), "still on the ground"))
				.thenIdle(45)
				.thenExecute(() -> {
					rig.check(rig.stored(Items.OAK_SAPLING) == 2, "saplings " + rig.stored(Items.OAK_SAPLING));
					rig.check(rig.stored(Items.APPLE) == 2, "apples " + rig.stored(Items.APPLE));
					rig.check(diamond.isAlive(), "took a diamond");
					rig.check(far.isAlive(), "took an apple from too far away");
				})
				.thenSucceed();
	}

	static void leavesItWithoutTheTreeFeller(GameTestHelper helper) {
		FarmingTestRig rig = new FarmingTestRig(helper, CABLE, Direction.EAST, true);
		ItemEntity sapling = drop(helper, Items.OAK_SAPLING, 3, 4);
		helper.startSequence()
				.thenIdle(StockKeeperTests.BOOT_TICKS)
				.thenExecute(() -> rig.install(FarmingContent.cropHarvesterModule.get(), 1))
				.thenIdle(60)
				.thenExecute(() -> rig.check(sapling.isAlive(), "the Crop Harvester took a sapling"))
				.thenSucceed();
	}

	/** Two of an item at rest at the plane's height. */
	private static ItemEntity drop(GameTestHelper helper, Item item, int x, int z) {
		Vec3 at = helper.absoluteVec(new Vec3(x + 0.5, 2, z + 0.5));
		ItemEntity drop = new ItemEntity(helper.getLevel(), at.x, at.y, at.z, new ItemStack(item, 2), 0, 0, 0);
		drop.setNoGravity(true);
		helper.getLevel().addFreshEntity(drop);
		return drop;
	}

	private FallenDropTests() {
	}
}
