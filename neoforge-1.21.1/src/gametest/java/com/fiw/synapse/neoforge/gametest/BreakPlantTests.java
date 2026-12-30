package com.fiw.synapse.neoforge.gametest;

import com.fiw.synapse.farming.FarmingContent;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CocoaBlock;
import net.minecraft.world.level.block.LeavesBlock;

/** What grows on a plant the Harvesting Plane takes. */
final class BreakPlantTests {
	/** 1.21.1 has no cactus flowers. Take both tips and the middle block, leaving both roots. */
	static void cactusFlowers(GameTestHelper helper) {
		FarmingTestRig rig = new FarmingTestRig(helper, new BlockPos(1, 2, 2), Direction.EAST, true);
		rig.set(2, 0, 0, Blocks.STONE);
		rig.set(2, 0, 4, Blocks.STONE);
		rig.set(2, 1, 0, Blocks.SAND);
		// The 1.21.1 test enclosure would break a cactus touching its wall.
		rig.set(2, 2, -1, Blocks.AIR);
		rig.set(2, 3, -1, Blocks.AIR);
		rig.set(2, 2, 0, Blocks.CACTUS);
		rig.set(2, 3, 0, Blocks.CACTUS);
		rig.set(2, 1, 4, Blocks.SAND);
		rig.set(2, 2, 4, Blocks.CACTUS);
		rig.set(2, 3, 4, Blocks.CACTUS);
		rig.set(2, 4, 4, Blocks.CACTUS);
		helper.startSequence()
				.thenIdle(StockKeeperTests.BOOT_TICKS)
				.thenExecute(() -> {
					rig.install(FarmingContent.cropHarvesterModule.get(), 1);
					rig.install(FarmingContent.rangeCard.get(), 2);
				})
				.thenWaitUntil(() -> {
					rig.expect(2, 3, 0, Blocks.AIR);
					rig.expect(2, 3, 4, Blocks.AIR);
				})
				.thenIdle(5)
				.thenExecute(() -> {
					rig.expect(2, 2, 0, Blocks.CACTUS);
					rig.expect(2, 2, 4, Blocks.CACTUS);
					rig.expect(2, 4, 4, Blocks.AIR);
					rig.check(rig.stored(Items.CACTUS) == 3, "cactus " + rig.stored(Items.CACTUS));
				})
				.thenSucceed();
	}

	/** Cocoa on the trunk of a felled tree breaks with its log: the beans go to the network too. */
	static void cocoaOnAFelledTree(GameTestHelper helper) {
		FarmingTestRig rig = new FarmingTestRig(helper, new BlockPos(1, 2, 2), Direction.EAST, true);
		rig.set(2, 1, 2, Blocks.DIRT);
		for (int y = 2; y <= 5; y++) {
			rig.set(2, y, 2, Blocks.JUNGLE_LOG);
		}
		rig.canopy(2, 5, 2, Blocks.JUNGLE_LEAVES.defaultBlockState().setValue(LeavesBlock.DISTANCE, 1));
		rig.set(2, 3, 1, Blocks.COCOA.defaultBlockState().setValue(CocoaBlock.AGE, 2)
				.setValue(CocoaBlock.FACING, Direction.SOUTH));
		helper.startSequence()
				.thenIdle(StockKeeperTests.BOOT_TICKS)
				.thenExecute(() -> rig.install(FarmingContent.treeFellerModule.get(), 1))
				.thenWaitUntil(() -> rig.expect(2, 2, 2, Blocks.AIR))
				.thenIdle(5)
				.thenExecute(() -> {
					rig.expect(2, 3, 1, Blocks.AIR);
					rig.check(rig.stored(Items.COCOA_BEANS) >= 2, "beans " + rig.stored(Items.COCOA_BEANS));
					rig.check(helper.getEntities(EntityType.ITEM, new BlockPos(2, 3, 1), 4).stream()
							.noneMatch(item -> item.getItem().is(Items.COCOA_BEANS)), "beans on the ground");
				})
				.thenSucceed();
	}

	private BreakPlantTests() {
	}
}
