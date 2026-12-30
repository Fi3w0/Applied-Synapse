package com.fiw.synapse.gametest;

import com.fiw.synapse.farming.FarmingContent;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;

/** Modded crops of two blocks and trees that bear fruit, each named by id: the mods are not compiled against. */
final class TallCropTests {
	private static final int WORK = 160;

	/** Hemp makes a new top as long as its root stands. */
	static void hempKeepsItsRoot(GameTestHelper helper) {
		FarmingTestRig rig = field(helper);
		BlockState hemp = grown("bottom4");
		rig.set(2, 2, 2, hemp);
		rig.set(2, 3, 2, grown("top0"));
		work(helper, rig, () -> {
			rig.expect(2, 2, 2, hemp);
			long fiber = rig.stored(ModdedCropTests.item("immersiveengineering:hemp_fiber"));
			rig.check(fiber >= 1, "no hemp fiber");
		});
	}

	private static BlockState grown(String part) {
		return ModdedCropTests.block("immersiveengineering:hemp").getStateDefinition().getPossibleStates().stream()
				.filter(state -> state.toString().contains("growth=" + part)).findFirst().orElseThrow();
	}

	/** Each half has a cob of its own: a root that is ripe first waits for the top. */
	static void cornWaitsForItsTop(GameTestHelper helper) {
		FarmingTestRig rig = field(helper);
		corn(rig, 1, 7);
		corn(rig, 3, 2);
		work(helper, rig, () -> {
			rig.check(helper.getBlockState(new BlockPos(2, 2, 1)).isAir(), "ripe corn was left");
			rig.expect(2, 2, 3, ModdedCropTests.block("corn_delight:corn_crop"));
			rig.expect(2, 3, 3, ModdedCropTests.block("corn_delight:corn_crop"));
			long corn = rig.stored(ModdedCropTests.item("corn_delight:corn"));
			rig.check(corn == 2, "corn " + corn);
		});
	}

	private static void corn(FarmingTestRig rig, int z, int topAge) {
		BlockState top = ModdedCropTests.aged("corn_delight:corn_crop", topAge);
		var upper = (BooleanProperty) top.getBlock().getStateDefinition().getProperty("upper");
		rig.set(2, 2, z, ModdedCropTests.aged("corn_delight:corn_crop", 7));
		rig.set(2, 3, z, top.setValue(upper, true));
	}

	/** Apples are picked, and leaves without any are not torn off. */
	static void fruitLeavesStay(GameTestHelper helper) {
		FarmingTestRig rig = field(helper);
		BlockState bare = ModdedCropTests.aged("vinery:apple_leaves", 3)
				.setValue(BlockStateProperties.PERSISTENT, true);
		var fruit = (BooleanProperty) bare.getBlock().getStateDefinition().getProperty("has_apples");
		rig.set(2, 2, 1, bare);
		rig.set(2, 2, 3, bare.setValue(fruit, true));
		work(helper, rig, () -> {
			rig.expect(2, 2, 1, bare.getBlock());
			rig.expect(2, 2, 3, bare.getBlock());
			rig.check(rig.stored(Items.APPLE) >= 1, "no apples");
		});
	}

	private static void work(GameTestHelper helper, FarmingTestRig rig, Runnable check) {
		helper.startSequence()
				.thenIdle(StockKeeperTests.BOOT_TICKS)
				.thenExecute(() -> {
					rig.install(FarmingContent.rangeCard.get(), 1);
					rig.install(appeng.core.definitions.AEItems.SPEED_CARD.asItem(), 3);
					rig.install(FarmingContent.cropHarvesterModule.get(), 1);
				})
				.thenIdle(WORK)
				.thenExecute(check)
				.thenSucceed();
	}

	private static FarmingTestRig field(GameTestHelper helper) {
		FarmingTestRig rig = new FarmingTestRig(helper, new BlockPos(0, 2, 2), Direction.EAST, true);
		for (int x = 1; x < 5; x++) {
			for (int z = 0; z < 5; z++) {
				rig.set(x, 1, z, FarmingTestRig.farmland());
			}
		}
		return rig;
	}

	private TallCropTests() {
	}
}
