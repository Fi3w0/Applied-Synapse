package com.fiw.synapse.neoforge.gametest;

import com.fiw.synapse.farming.FarmingContent;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.NetherWartBlock;
import net.minecraft.world.level.block.state.BlockState;

import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.GenericStack;
import appeng.api.storage.cells.ICellWorkbenchItem;
import appeng.blockentity.storage.DriveBlockEntity;
import appeng.core.definitions.AEItems;

/** A Harvesting Plane on a network that has room for some of what grows there, but not for all of it. */
final class BreakFullTests {
	private static final BlockPos CABLE = new BlockPos(1, 2, 2);

	/** Ripe nether wart nobody has room for, between two ripe wheat plants. */
	static void otherCrops(GameTestHelper helper) {
		FarmingTestRig rig = wheatOnly(helper);
		for (int z = 1; z <= 3; z++) {
			rig.set(2, 1, z, Blocks.SOUL_SAND);
			rig.set(2, 2, z, Blocks.NETHER_WART.defaultBlockState().setValue(NetherWartBlock.AGE, 3));
		}
		wheat(rig, 0);
		wheat(rig, 4);
		harvestsTheWheat(helper, rig);
	}

	/** More ripe plants without room than the plane looks at in one go, all of them before the wheat. */
	static void manyOtherCrops(GameTestHelper helper) {
		FarmingTestRig rig = wheatOnly(helper);
		for (int x = 2; x <= 6; x++) {
			for (int z = 0; z <= 4; z++) {
				rig.set(x, 1, z, Blocks.SOUL_SAND);
				rig.set(x, 2, z, Blocks.NETHER_WART.defaultBlockState().setValue(NetherWartBlock.AGE, 3));
			}
		}
		rig.set(6, 1, 0, FarmingTestRig.farmland());
		rig.set(6, 1, 4, FarmingTestRig.farmland());
		rig.set(6, 2, 0, ripeWheat());
		rig.set(6, 2, 4, ripeWheat());
		helper.startSequence()
				.thenIdle(StockKeeperTests.BOOT_TICKS)
				.thenExecute(() -> modules(rig))
				.thenWaitUntil(() -> {
					rig.expect(6, 2, 0, Blocks.AIR);
					rig.expect(6, 2, 4, Blocks.AIR);
				})
				.thenExecute(() -> rig.check(rig.stored(Items.WHEAT) == 2, "wheat " + rig.stored(Items.WHEAT)))
				.thenSucceed();
	}

	/** A tree whose logs have no room, next to ripe wheat. It is felled once there is room. */
	static void cropsBesideATree(GameTestHelper helper) {
		FarmingTestRig rig = wheatOnly(helper);
		rig.set(2, 1, 2, Blocks.DIRT);
		rig.oak(4);
		wheat(rig, 0);
		wheat(rig, 4);
		helper.startSequence()
				.thenIdle(StockKeeperTests.BOOT_TICKS)
				.thenExecute(() -> {
					rig.install(FarmingContent.treeFellerModule.get(), 1);
					modules(rig);
				})
				.thenWaitUntil(() -> {
					rig.expect(2, 2, 0, Blocks.AIR);
					rig.expect(2, 2, 4, Blocks.AIR);
				})
				.thenWaitUntil(() -> rig.check(rig.plane.lacksRoom(), "the plane does not say it has no room for the tree"))
				.thenExecute(() -> {
					rig.expect(2, 2, 2, Blocks.OAK_LOG);
					rig.expect(2, 5, 2, Blocks.OAK_LOG);
					DriveBlockEntity.class.cast(helper.getBlockEntity(CABLE.above())).getInternalInventory()
							.setItemDirect(1, AEItems.ITEM_CELL_64K.stack());
				})
				.thenWaitUntil(() -> {
					rig.expect(2, 2, 2, Blocks.AIR);
					rig.expect(2, 5, 2, Blocks.AIR);
				})
				.thenExecute(() -> rig.check(rig.stored(Items.OAK_LOG) == 4, "logs " + rig.stored(Items.OAK_LOG)))
				.thenSucceed();
	}

	private static void harvestsTheWheat(GameTestHelper helper, FarmingTestRig rig) {
		helper.startSequence()
				.thenIdle(StockKeeperTests.BOOT_TICKS)
				.thenExecute(() -> modules(rig))
				.thenWaitUntil(() -> {
					rig.expect(2, 2, 0, Blocks.AIR);
					rig.expect(2, 2, 4, Blocks.AIR);
				})
				.thenWaitUntil(() -> rig.check(rig.plane.lacksRoom(), "the plane does not say it has no room for the wart"))
				.thenExecute(() -> {
					rig.check(rig.stored(Items.WHEAT) == 2, "wheat " + rig.stored(Items.WHEAT));
					rig.expect(2, 2, 2, Blocks.NETHER_WART);
				})
				.thenSucceed();
	}

	private static void modules(FarmingTestRig rig) {
		rig.install(FarmingContent.cropHarvesterModule.get(), 1);
		rig.install(FarmingContent.rangeCard.get(), 2);
	}

	private static void wheat(FarmingTestRig rig, int z) {
		rig.set(2, 1, z, FarmingTestRig.farmland());
		rig.set(2, 2, z, ripeWheat());
	}

	private static BlockState ripeWheat() {
		return Blocks.WHEAT.defaultBlockState().setValue(CropBlock.AGE, CropBlock.MAX_AGE);
	}

	/** A plane on a network whose only cell takes wheat and its seeds. */
	private static FarmingTestRig wheatOnly(GameTestHelper helper) {
		FarmingTestRig rig = new FarmingTestRig(helper, CABLE, Direction.EAST, false);
		var cell = AEItems.ITEM_CELL_64K.stack();
		var filter = ((ICellWorkbenchItem) cell.getItem()).getConfigInventory(cell);
		int slot = 0;
		for (Item item : new Item[] { Items.WHEAT, Items.WHEAT_SEEDS }) {
			filter.setStack(slot++, new GenericStack(AEItemKey.of(item), 1));
		}
		DriveBlockEntity.class.cast(helper.getBlockEntity(CABLE.above())).getInternalInventory().setItemDirect(0, cell);
		return rig;
	}

	private BreakFullTests() {
	}
}
