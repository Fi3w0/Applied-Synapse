package com.fiw.synapse.neoforge.gametest;

import com.fiw.synapse.farming.FarmingContent;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.NetherWartBlock;

import appeng.core.definitions.AEItems;

/** The Replant Module: crops come back young and cost one seed; without it they stay gone. */
final class ReplantTests {
	private static final BlockPos CABLE = new BlockPos(2, 3, 2);

	static void replantsFromDropsAndNetwork(GameTestHelper helper) {
		FarmingTestRig rig = field(helper);
		helper.startSequence()
				.thenIdle(StockKeeperTests.BOOT_TICKS)
				.thenExecute(() -> {
					rig.install(FarmingContent.cropHarvesterModule.get(), 1);
					rig.install(FarmingContent.replantModule.get(), 1);
					rig.install(FarmingContent.rangeCard.get(), 1);
					rig.install(AEItems.SPEED_CARD.asItem(), 3);
				})
				.thenWaitUntil(() -> {
					rig.check(rig.stored(Items.WHEAT) == 1, "wheat " + rig.stored(Items.WHEAT));
					rig.check(rig.stored(Items.NETHER_WART) >= 1, "no wart yet");
				})
				.thenIdle(40)
				.thenExecute(() -> {
					// Young plants may age on a random tick, so only the block is compared.
					rig.expect(1, 2, 2, Blocks.WHEAT);
					rig.expect(3, 2, 2, Blocks.NETHER_WART);
					rig.check(helper.getBlockState(new BlockPos(1, 2, 2)).getValue(CropBlock.AGE) < 7, "not young");
					rig.check(helper.getBlockState(new BlockPos(3, 2, 2)).getValue(NetherWartBlock.AGE) < 3,
							"wart not young");
					// Two to four warts drop and one goes back in the ground.
					rig.check(rig.stored(Items.NETHER_WART) <= 3, "wart " + rig.stored(Items.NETHER_WART));
				})
				.thenSucceed();
	}

	static void staysEmptyWithoutTheModule(GameTestHelper helper) {
		FarmingTestRig rig = field(helper);
		helper.startSequence()
				.thenIdle(StockKeeperTests.BOOT_TICKS)
				.thenExecute(() -> {
					rig.install(FarmingContent.cropHarvesterModule.get(), 1);
					rig.install(FarmingContent.rangeCard.get(), 1);
					rig.install(AEItems.SPEED_CARD.asItem(), 3);
				})
				.thenWaitUntil(() -> rig.check(rig.stored(Items.WHEAT) == 1, "no wheat"))
				.thenIdle(60)
				.thenExecute(() -> {
					rig.expect(1, 2, 2, Blocks.AIR);
					rig.expect(3, 2, 2, Blocks.AIR);
				})
				.thenSucceed();
	}

	private static FarmingTestRig field(GameTestHelper helper) {
		FarmingTestRig rig = new FarmingTestRig(helper, CABLE, Direction.DOWN, true);
		rig.set(1, 1, 2, FarmingTestRig.farmland());
		rig.set(1, 2, 2, ((CropBlock) Blocks.WHEAT).getStateForAge(7));
		rig.set(3, 1, 2, Blocks.SOUL_SAND);
		rig.set(3, 2, 2, Blocks.NETHER_WART.defaultBlockState().setValue(NetherWartBlock.AGE, 3));
		// Wheat only takes root with light.
		rig.set(2, 2, 2, Blocks.GLOWSTONE);
		return rig;
	}

	private ReplantTests() {
	}
}
