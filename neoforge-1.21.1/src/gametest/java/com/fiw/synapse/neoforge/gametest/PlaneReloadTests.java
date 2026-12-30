package com.fiw.synapse.neoforge.gametest;

import com.fiw.synapse.farming.FarmingContent;
import com.fiw.synapse.farming.HarvestPlanePart;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;

import appeng.api.parts.IPartHost;
import appeng.api.parts.PartHelper;
import appeng.api.util.AEColor;
import appeng.core.definitions.AEParts;

/** A plane saved and loaded halfway through a tree, and planes side by side joining up. */
final class PlaneReloadTests {
	private static final BlockPos CABLE = new BlockPos(1, 2, 2);
	private static final int LOGS = 6;

	/** Save and load the cable block mid-fell: the rest of the tree falls, no log twice or lost. */
	static void reloadMidFell(GameTestHelper helper) {
		FarmingTestRig rig = new FarmingTestRig(helper, CABLE, Direction.EAST, true);
		rig.set(2, 1, 2, Blocks.DIRT);
		rig.oak(LOGS);
		HarvestPlanePart[] plane = { rig.plane };
		helper.startSequence()
				.thenIdle(StockKeeperTests.BOOT_TICKS)
				.thenExecute(() -> rig.install(FarmingContent.treeFellerModule.get(), 1))
				.thenWaitUntil(() -> rig.check(logsLeft(helper) <= LOGS - 2, "not two logs yet"))
				.thenExecute(() -> {
					rig.check(logsLeft(helper) > 0, "the tree fell before the reload");
					plane[0] = reload(helper);
					rig.check(plane[0] != rig.plane, "the part was not loaded again");
				})
				.thenWaitUntil(() -> rig.check(logsLeft(helper) == 0, "logs left: " + logsLeft(helper)))
				.thenIdle(40)
				.thenExecute(() -> {
					long stored = plane[0].getMainNode().getGrid().getStorageService().getInventory()
							.getAvailableStacks().get(appeng.api.stacks.AEItemKey.of(Items.OAK_LOG));
					rig.check(stored == LOGS, "logs stored: " + stored);
					rig.expect(2, 1, 2, Blocks.DIRT);
				})
				.thenSucceed();
	}

	/** Three planes in a row: the middle one joins both sides, a lone plane joins nothing. */
	static void neighboursJoin(GameTestHelper helper) {
		HarvestPlanePart[] row = new HarvestPlanePart[3];
		for (int i = 0; i < 3; i++) {
			BlockPos pos = helper.absolutePos(new BlockPos(1, 2, 1 + i));
			PartHelper.setPart(helper.getLevel(), pos, null, null, AEParts.GLASS_CABLE.item(AEColor.TRANSPARENT));
			row[i] = PartHelper.setPart(helper.getLevel(), pos, Direction.UP, null, FarmingContent.plane.get());
		}
		BlockPos alone = helper.absolutePos(new BlockPos(3, 2, 3));
		PartHelper.setPart(helper.getLevel(), alone, null, null, AEParts.GLASS_CABLE.item(AEColor.TRANSPARENT));
		HarvestPlanePart single = PartHelper.setPart(helper.getLevel(), alone, Direction.UP, null,
				FarmingContent.plane.get());
		helper.startSequence()
				.thenIdle(5)
				.thenExecute(() -> {
					var middle = row[1].getConnections();
					int joined = (middle.isUp() ? 1 : 0) + (middle.isDown() ? 1 : 0) + (middle.isLeft() ? 1 : 0)
							+ (middle.isRight() ? 1 : 0);
					StockKeeperTests.check(helper, joined == 2, "the middle plane joins " + joined + " sides");
					var lone = single.getConnections();
					StockKeeperTests.check(helper, !lone.isUp() && !lone.isDown() && !lone.isLeft() && !lone.isRight(),
							"a lone plane joined something");
				})
				.thenSucceed();
	}

	private static int logsLeft(GameTestHelper helper) {
		int left = 0;
		for (int y = 2; y < 2 + LOGS; y++) {
			if (helper.getBlockState(new BlockPos(2, y, 2)).is(Blocks.OAK_LOG)) {
				left++;
			}
		}
		return left;
	}

	/** What a chunk unload and load does to the cable block: save, drop, load a new one. */
	private static HarvestPlanePart reload(GameTestHelper helper) {
		var level = helper.getLevel();
		var registries = level.registryAccess();
		BlockPos pos = helper.absolutePos(CABLE);
		BlockEntity old = level.getBlockEntity(pos);
		var saved = old.saveWithFullMetadata(registries);
		level.removeBlockEntity(pos);
		BlockEntity loaded = BlockEntity.loadStatic(pos, level.getBlockState(pos), saved, registries);
		level.setBlockEntity(loaded);
		return (HarvestPlanePart) ((IPartHost) loaded).getPart(Direction.EAST);
	}

	private PlaneReloadTests() {
	}
}
