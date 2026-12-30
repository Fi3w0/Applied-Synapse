package com.fiw.synapse.neoforge.gametest;

import com.fiw.synapse.farming.FarmingContent;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;

import appeng.core.definitions.AEItems;

/** Edge cases for the Tree Feller: player builds, huge structures, mid-fell swaps and nether fungi. */
final class TreeEdgeTests {
	private static final BlockPos CABLE = new BlockPos(1, 2, 2);

	/** Stripped logs and 6-sided bark wood blocks are player builds, never natural trees. */
	static void leavesStrippedAndWoodBuildsAlone(GameTestHelper helper) {
		FarmingTestRig rig = new FarmingTestRig(helper, CABLE, Direction.EAST, true);
		BlockState natural = Blocks.OAK_LEAVES.defaultBlockState().setValue(LeavesBlock.DISTANCE, 1);
		// Stripped oak log pillar touching 5 natural leaves.
		for (int y = 2; y <= 5; y++) {
			rig.set(2, y, 2, Blocks.STRIPPED_OAK_LOG);
		}
		rig.canopy(2, 5, 2, natural);
		// Crafted 6-sided oak wood pillar touching 5 natural leaves.
		for (int y = 2; y <= 5; y++) {
			rig.set(4, y, 2, Blocks.OAK_WOOD);
		}
		rig.canopy(4, 5, 2, natural);
		// Stripped crimson stem pillar touching 5 nether wart blocks.
		for (int y = 2; y <= 5; y++) {
			rig.set(2, y, 4, Blocks.STRIPPED_CRIMSON_STEM);
		}
		rig.canopy(2, 5, 4, Blocks.NETHER_WART_BLOCK.defaultBlockState());

		helper.startSequence()
				.thenIdle(StockKeeperTests.BOOT_TICKS)
				.thenExecute(() -> {
					rig.install(FarmingContent.treeFellerModule.get(), 1);
					rig.install(FarmingContent.rangeCard.get(), 2);
					rig.install(AEItems.SPEED_CARD.asItem(), 3);
				})
				.thenIdle(120)
				.thenExecute(() -> {
					rig.check(rig.plane.isActive(), "the plane never ran");
					for (int y = 2; y <= 5; y++) {
						rig.expect(2, y, 2, Blocks.STRIPPED_OAK_LOG);
						rig.expect(4, y, 2, Blocks.OAK_WOOD);
						rig.expect(2, y, 4, Blocks.STRIPPED_CRIMSON_STEM);
					}
					rig.check(rig.stored(Items.STRIPPED_OAK_LOG) == 0, "stripped oak was taken");
					rig.check(rig.stored(Items.OAK_WOOD) == 0, "oak wood was taken");
					rig.check(rig.stored(Items.STRIPPED_CRIMSON_STEM) == 0, "stripped crimson was taken");
				})
				.thenSucceed();
	}

	/** A wide log wall extending past the tree spread limit must be rejected, not partially chopped. */
	static void leavesWideLogStructureAlone(GameTestHelper helper) {
		FarmingTestRig rig = new FarmingTestRig(helper, CABLE, Direction.EAST, true);
		BlockState natural = Blocks.OAK_LEAVES.defaultBlockState().setValue(LeavesBlock.DISTANCE, 1);
		// 14 blocks long along X (> MAX_SPREAD = 8) by 4 high = 56 logs, with natural leaves on top.
		for (int x = 2; x <= 15; x++) {
			for (int y = 2; y <= 5; y++) {
				rig.set(x, y, 2, Blocks.OAK_LOG);
			}
		}
		for (int x = 2; x <= 6; x++) {
			rig.set(x, 6, 2, natural);
		}

		helper.startSequence()
				.thenIdle(StockKeeperTests.BOOT_TICKS)
				.thenExecute(() -> {
					rig.install(FarmingContent.treeFellerModule.get(), 1);
					rig.install(AEItems.SPEED_CARD.asItem(), 4);
				})
				.thenIdle(120)
				.thenExecute(() -> {
					rig.check(rig.plane.isActive(), "the plane never ran");
					for (int x = 2; x <= 15; x++) {
						for (int y = 2; y <= 5; y++) {
							rig.expect(x, y, 2, Blocks.OAK_LOG);
						}
					}
					rig.check(rig.stored(Items.OAK_LOG) == 0, "logs taken from wide wall: " + rig.stored(Items.OAK_LOG));
				})
				.thenSucceed();
	}

	/** A compact log structure exceeding maxTreeLogs (256) stays untouched even with natural leaves. */
	static void leavesCompactHugeLogStructureAlone(GameTestHelper helper) {
		FarmingTestRig rig = new FarmingTestRig(helper, CABLE, Direction.EAST, true);
		BlockState natural = Blocks.OAK_LEAVES.defaultBlockState().setValue(LeavesBlock.DISTANCE, 1);
		// 7x7x6 solid/hollow tower within +/-6 blocks = 294 logs (> 256).
		for (int x = 2; x <= 8; x++) {
			for (int z = 0; z <= 6; z++) {
				for (int y = 2; y <= 7; y++) {
					rig.set(x, y, z, Blocks.OAK_LOG);
				}
			}
		}
		for (int x = 3; x <= 7; x++) {
			rig.set(x, 8, 2, natural);
		}

		helper.startSequence()
				.thenIdle(StockKeeperTests.BOOT_TICKS)
				.thenExecute(() -> {
					rig.install(FarmingContent.treeFellerModule.get(), 1);
					rig.install(AEItems.SPEED_CARD.asItem(), 4);
				})
				.thenIdle(120)
				.thenExecute(() -> {
					rig.check(rig.plane.isActive(), "the plane never ran");
					rig.expect(2, 2, 2, Blocks.OAK_LOG);
					rig.expect(5, 7, 3, Blocks.OAK_LOG);
					rig.check(rig.stored(Items.OAK_LOG) == 0, "logs taken from huge tower: " + rig.stored(Items.OAK_LOG));
				})
				.thenSucceed();
	}

	/** Mid-fell, replacing queued blocks with another log species, stripped log, or wart block spares them. */
	static void sparesBlocksSwappedInMidFell(GameTestHelper helper) {
		FarmingTestRig rig = new FarmingTestRig(helper, CABLE, Direction.EAST, true);
		BlockState natural = Blocks.OAK_LEAVES.defaultBlockState().setValue(LeavesBlock.DISTANCE, 1);
		for (int y = 2; y <= 7; y++) {
			rig.set(2, y, 2, Blocks.OAK_LOG);
		}
		rig.canopy(2, 7, 2, natural);

		helper.startSequence()
				.thenIdle(StockKeeperTests.BOOT_TICKS)
				.thenExecute(() -> rig.install(FarmingContent.treeFellerModule.get(), 1))
				// Wait for the top log (y=7) to be broken, so the rest is queued.
				.thenWaitUntil(() -> rig.expect(2, 7, 2, Blocks.AIR))
				.thenExecute(() -> {
					// Swap three queued positions with player blocks of other kinds.
					rig.set(2, 4, 2, Blocks.STRIPPED_OAK_LOG);
					rig.set(2, 3, 2, Blocks.SPRUCE_LOG);
					rig.set(3, 7, 2, Blocks.NETHER_WART_BLOCK);
					rig.install(AEItems.SPEED_CARD.asItem(), 4);
				})
				.thenWaitUntil(() -> {
					rig.expect(2, 2, 2, Blocks.AIR);
					rig.expect(2, 5, 2, Blocks.AIR);
					rig.expect(2, 6, 2, Blocks.AIR);
					rig.expect(2, 8, 2, Blocks.AIR);
				})
				.thenIdle(40)
				.thenExecute(() -> {
					rig.expect(2, 4, 2, Blocks.STRIPPED_OAK_LOG);
					rig.expect(2, 3, 2, Blocks.SPRUCE_LOG);
					rig.expect(3, 7, 2, Blocks.NETHER_WART_BLOCK);
					rig.check(rig.stored(Items.OAK_LOG) == 4, "oak logs " + rig.stored(Items.OAK_LOG));
					rig.check(rig.stored(Items.STRIPPED_OAK_LOG) == 0, "stripped log broken");
					rig.check(rig.stored(Items.SPRUCE_LOG) == 0, "spruce log broken");
					rig.check(rig.stored(Items.NETHER_WART_BLOCK) == 0, "wart block broken");
				})
				.thenSucceed();
	}

	/** Crimson stems only match nether wart blocks; warped wart blocks next to a crimson stem do not fell it. */
	static void netherFungiRequireMatchingWartBlocks(GameTestHelper helper) {
		FarmingTestRig rig = new FarmingTestRig(helper, CABLE, Direction.EAST, true);
		// Mismatched: crimson stem + warped wart blocks (should stay).
		for (int y = 2; y <= 4; y++) {
			rig.set(2, y, 1, Blocks.CRIMSON_STEM);
		}
		rig.canopy(2, 4, 1, Blocks.WARPED_WART_BLOCK.defaultBlockState());
		// Matched: warped stem + warped wart blocks (should fall).
		for (int y = 2; y <= 4; y++) {
			rig.set(2, y, 3, Blocks.WARPED_STEM);
		}
		rig.canopy(2, 4, 3, Blocks.WARPED_WART_BLOCK.defaultBlockState());

		helper.startSequence()
				.thenIdle(StockKeeperTests.BOOT_TICKS)
				.thenExecute(() -> {
					rig.install(FarmingContent.treeFellerModule.get(), 1);
					rig.install(FarmingContent.rangeCard.get(), 1);
					rig.install(AEItems.SPEED_CARD.asItem(), 4);
				})
				.thenWaitUntil(() -> {
					for (int y = 2; y <= 5; y++) {
						rig.expect(2, y, 3, Blocks.AIR);
					}
				})
				.thenIdle(60)
				.thenExecute(() -> {
					for (int y = 2; y <= 4; y++) {
						rig.expect(2, y, 1, Blocks.CRIMSON_STEM);
					}
					rig.expect(2, 5, 1, Blocks.WARPED_WART_BLOCK);
					rig.check(rig.stored(Items.CRIMSON_STEM) == 0, "mismatched crimson felled");
					rig.check(rig.stored(Items.WARPED_STEM) == 3, "warped stems " + rig.stored(Items.WARPED_STEM));
					rig.check(rig.stored(Items.WARPED_WART_BLOCK) == 5, "warped wart " + rig.stored(Items.WARPED_WART_BLOCK));
				})
				.thenSucceed();
	}

	private TreeEdgeTests() {
	}
}
