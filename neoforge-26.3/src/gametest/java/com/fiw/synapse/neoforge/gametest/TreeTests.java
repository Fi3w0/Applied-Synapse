package com.fiw.synapse.neoforge.gametest;

import com.fiw.synapse.farming.FarmingContent;
import com.fiw.synapse.farming.HarvestPlaneMenu;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;

import appeng.menu.SlotSemantics;

/** The Tree Feller module, and the plane's menu and recipes. */
final class TreeTests {
	private static final BlockPos CABLE = new BlockPos(1, 2, 2);

	/** A four log tree falls with its natural leaves; a player's leaves and planks stay. */
	static void fellsAWholeTree(GameTestHelper helper) {
		FarmingTestRig rig = new FarmingTestRig(helper, CABLE, Direction.EAST, true);
		BlockState natural = Blocks.OAK_LEAVES.defaultBlockState().setValue(LeavesBlock.DISTANCE, 1);
		BlockState placed = Blocks.OAK_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true)
				.setValue(LeavesBlock.DISTANCE, 1);
		rig.set(2, 1, 2, Blocks.DIRT);
		for (int y = 2; y <= 5; y++) {
			rig.set(2, y, 2, Blocks.OAK_LOG);
		}
		rig.set(1, 5, 2, natural);
		rig.set(3, 5, 2, natural);
		rig.set(2, 5, 1, natural);
		rig.set(2, 5, 3, natural);
		rig.set(2, 6, 2, natural);
		rig.set(2, 4, 1, placed);
		rig.set(3, 2, 2, Blocks.OAK_PLANKS);
		helper.startSequence()
				.thenIdle(StockKeeperTests.BOOT_TICKS)
				.thenExecute(() -> {
					rig.install(FarmingContent.treeFellerModule.get(), 1);
					rig.install(appeng.core.definitions.AEItems.SPEED_CARD.asItem(), 4);
				})
				.thenWaitUntil(() -> {
					for (int y = 2; y <= 6; y++) {
						rig.expect(2, y, 2, Blocks.AIR);
					}
					rig.expect(1, 5, 2, Blocks.AIR);
					rig.expect(2, 5, 3, Blocks.AIR);
				})
				.thenIdle(40)
				.thenExecute(() -> {
					rig.expect(2, 4, 1, Blocks.OAK_LEAVES);
					rig.expect(3, 2, 2, Blocks.OAK_PLANKS);
					rig.expect(2, 1, 2, Blocks.DIRT);
					rig.check(rig.stored(Items.OAK_LOG) == 4, "logs " + rig.stored(Items.OAK_LOG));
				})
				.thenSucceed();
	}

	/** Logs without natural leaves are a building. A crop harvester never takes logs either. */
	static void leavesLogBuildingsAlone(GameTestHelper helper) {
		FarmingTestRig rig = new FarmingTestRig(helper, CABLE, Direction.EAST, true);
		BlockState placed = Blocks.OAK_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true);
		for (int y = 2; y <= 5; y++) {
			rig.set(2, y, 2, Blocks.OAK_LOG);
			rig.set(3, y, 2, placed);
		}
		helper.startSequence()
				.thenIdle(StockKeeperTests.BOOT_TICKS)
				.thenExecute(() -> {
					rig.install(FarmingContent.treeFellerModule.get(), 1);
					rig.install(FarmingContent.cropHarvesterModule.get(), 1);
				})
				.thenIdle(100)
				.thenExecute(() -> {
					rig.check(rig.plane.isActive(), "the plane never ran");
					for (int y = 2; y <= 5; y++) {
						rig.expect(2, y, 2, Blocks.OAK_LOG);
						rig.expect(3, y, 2, Blocks.OAK_LEAVES);
					}
				})
				.thenSucceed();
	}

	static void menuAndRecipes(GameTestHelper helper) {
		FarmingTestRig rig = new FarmingTestRig(helper, CABLE, Direction.EAST, true);
		var player = helper.makeMockPlayer(GameType.SURVIVAL);
		var menu = new HarvestPlaneMenu(FarmingContent.menu.get(), 1, player.getInventory(), rig.plane);
		rig.check(menu.getSlots(SlotSemantics.UPGRADE).size() == 6, "upgrade slots");
		rig.install(FarmingContent.treeFellerModule.get(), 1);
		rig.check(!rig.plane.getUpgrades().addItems(
				FarmingContent.treeFellerModule.get().getDefaultInstance()).isEmpty(), "a second module fit");
		var recipes = helper.getLevel().getServer().getRecipeManager();
		for (String name : new String[] { "harvesting_plane", "tree_feller_module",
				"crop_harvester_module", "range_card" }) {
			var key = ResourceKey.create(Registries.RECIPE, com.fiw.synapse.AppliedSynapse.id(name));
			rig.check(recipes.byKey(key).isPresent(), "no recipe for " + name);
		}
		helper.succeed();
	}

	private TreeTests() {
	}
}
