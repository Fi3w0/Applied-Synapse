package com.fiw.synapse.neoforge.gametest;

import java.util.List;

import com.fiw.synapse.farming.FarmingContent;
import com.fiw.synapse.farming.HarvestPlanePart;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.phys.AABB;

import appeng.api.config.Actionable;
import appeng.api.config.PowerMultiplier;
import appeng.api.parts.IPartHost;
import appeng.api.parts.PartHelper;
import appeng.api.stacks.AEItemKey;
import appeng.api.util.AEColor;
import appeng.blockentity.networking.EnergyCellBlockEntity;
import appeng.blockentity.storage.DriveBlockEntity;
import appeng.core.definitions.AEBlocks;
import appeng.core.definitions.AEItems;
import appeng.core.definitions.AEParts;

/** Persistence, part removal, module removal and power-loss invariants mid-operation. */
final class FarmingLifecycleTests {
	private static final BlockPos CABLE = new BlockPos(1, 2, 2);

	/**
	 * Save and reload the cable bus mid-fell after the top logs touching leaves are already gone.
	 * The reloaded plane must finish the stump from saved NBT, spare a stripped log swapped in
	 * while offline, and conserve exact log counts without loss or duplication.
	 */
	static void saveAndReloadMidFell(GameTestHelper helper) {
		FarmingTestRig rig = new FarmingTestRig(helper, CABLE, Direction.EAST, true);
		BlockState natural = Blocks.OAK_LEAVES.defaultBlockState().setValue(LeavesBlock.DISTANCE, 1);
		BlockState placed = Blocks.OAK_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true)
				.setValue(LeavesBlock.DISTANCE, 1);
		for (int y = 2; y <= 7; y++) {
			rig.set(2, y, 2, Blocks.OAK_LOG);
		}
		rig.canopy(2, 7, 2, natural);
		rig.set(2, 4, 1, placed);
		rig.set(3, 2, 2, Blocks.OAK_PLANKS);

		ServerLevel level = helper.getLevel();
		BlockPos absCable = helper.absolutePos(CABLE);
		HarvestPlanePart[] reloaded = new HarvestPlanePart[1];

		helper.startSequence()
				.thenIdle(StockKeeperTests.BOOT_TICKS)
				.thenExecute(() -> rig.install(FarmingContent.treeFellerModule.get(), 1))
				// Wait until the top 2 logs (y=7, y=6) are felled; remaining stump (y=2..5) has no leaves.
				.thenWaitUntil(() -> {
					rig.expect(2, 7, 2, Blocks.AIR);
					rig.expect(2, 6, 2, Blocks.AIR);
					rig.check(rig.stored(Items.OAK_LOG) == 2, "logs before save " + rig.stored(Items.OAK_LOG));
				})
				.thenExecute(() -> {
					BlockEntity cableBe = level.getBlockEntity(absCable);
					BlockState cableState = level.getBlockState(absCable);
					rig.check(cableBe != null, "missing cable bus");
					CompoundTag saved = cableBe.saveWithFullMetadata(level.registryAccess());
					level.removeBlock(absCable, false);
					// Swap one queued position while offline to verify tree_log was saved too.
					rig.set(2, 3, 2, Blocks.STRIPPED_OAK_LOG);

					level.setBlock(absCable, cableState, Block.UPDATE_ALL);
					BlockEntity fresh = level.getBlockEntity(absCable);
					rig.check(fresh != null, "missing reloaded cable bus");
					fresh.loadWithComponents(
							TagValueInput.create(ProblemReporter.DISCARDING, level.registryAccess(), saved));
					fresh.setChanged();
					reloaded[0] = (HarvestPlanePart) ((IPartHost) fresh).getPart(Direction.EAST);
					rig.check(reloaded[0] != null, "plane missing after reload");
				})
				.thenIdle(StockKeeperTests.BOOT_TICKS)
				.thenExecute(() -> reloaded[0].getUpgrades().addItems(AEItems.SPEED_CARD.stack(4)))
				.thenWaitUntil(() -> {
					rig.expect(2, 5, 2, Blocks.AIR);
					rig.expect(2, 4, 2, Blocks.AIR);
					rig.expect(2, 2, 2, Blocks.AIR);
					rig.expect(2, 8, 2, Blocks.AIR);
					rig.expect(3, 7, 2, Blocks.AIR);
				})
				.thenIdle(40)
				.thenExecute(() -> {
					rig.expect(2, 3, 2, Blocks.STRIPPED_OAK_LOG);
					rig.expect(2, 4, 1, Blocks.OAK_LEAVES);
					rig.expect(3, 2, 2, Blocks.OAK_PLANKS);
					long logs = reloaded[0].getMainNode().getGrid().getStorageService().getInventory()
							.getAvailableStacks().get(AEItemKey.of(Items.OAK_LOG));
					rig.check(logs == 5, "expected 5 oak logs across reload, got " + logs);
					long stripped = reloaded[0].getMainNode().getGrid().getStorageService().getInventory()
							.getAvailableStacks().get(AEItemKey.of(Items.STRIPPED_OAK_LOG));
					rig.check(stripped == 0, "stripped log taken after reload");
					long looseLogs = countEntities(level, helper.absolutePos(new BlockPos(2, 5, 2)), 4, Items.OAK_LOG);
					rig.check(looseLogs == 0, "loose oak logs " + looseLogs);
				})
				.thenSucceed();
	}

	/** Removing the Harvesting Plane part mid-fell stops cleanly with exact log conservation. */
	static void partRemovedMidFellConservesDrops(GameTestHelper helper) {
		FarmingTestRig rig = new FarmingTestRig(helper, CABLE, Direction.EAST, true);
		BlockState natural = Blocks.OAK_LEAVES.defaultBlockState().setValue(LeavesBlock.DISTANCE, 1);
		for (int y = 2; y <= 7; y++) {
			rig.set(2, y, 2, Blocks.OAK_LOG);
		}
		rig.canopy(2, 7, 2, natural);
		BlockPos absCable = helper.absolutePos(CABLE);

		helper.startSequence()
				.thenIdle(StockKeeperTests.BOOT_TICKS)
				.thenExecute(() -> rig.install(FarmingContent.treeFellerModule.get(), 1))
				.thenWaitUntil(() -> {
					rig.expect(2, 7, 2, Blocks.AIR);
					rig.expect(2, 6, 2, Blocks.AIR);
				})
				.thenExecute(() -> {
					IPartHost host = (IPartHost) helper.getLevel().getBlockEntity(absCable);
					host.removePartFromSide(Direction.EAST);
				})
				.thenIdle(80)
				.thenExecute(() -> {
					var drive = helper.getBlockEntity(CABLE.above(), DriveBlockEntity.class);
					long stored = drive.getMainNode().getGrid().getStorageService().getInventory()
							.getAvailableStacks().get(AEItemKey.of(Items.OAK_LOG));
					long remaining = 0;
					for (int y = 2; y <= 7; y++) {
						if (helper.getBlockState(new BlockPos(2, y, 2)).is(Blocks.OAK_LOG)) {
							remaining++;
						}
					}
					long entities = countEntities(helper.getLevel(),
							helper.absolutePos(new BlockPos(2, 5, 2)), 4, Items.OAK_LOG);
					rig.check(stored >= 2 && remaining >= 3, "stored " + stored + ", remaining " + remaining);
					rig.check(stored + remaining + entities == 6,
							"log conservation failed: stored=" + stored + " world=" + remaining + " drops=" + entities);
				})
				.thenSucceed();
	}

	/** Removing only the Tree Feller module mid-fell stops felling, clears NBT, and keeps cropping. */
	static void fellerModuleRemovedMidFellStopsCleanly(GameTestHelper helper) {
		FarmingTestRig rig = new FarmingTestRig(helper, CABLE, Direction.EAST, true);
		BlockState natural = Blocks.OAK_LEAVES.defaultBlockState().setValue(LeavesBlock.DISTANCE, 1);
		for (int y = 2; y <= 7; y++) {
			rig.set(2, y, 2, Blocks.OAK_LOG);
		}
		rig.canopy(2, 7, 2, natural);
		rig.set(2, 1, 3, FarmingTestRig.farmland());
		rig.set(2, 2, 3, ((CropBlock) Blocks.WHEAT).getStateForAge(7));

		helper.startSequence()
				.thenIdle(StockKeeperTests.BOOT_TICKS)
				.thenExecute(() -> {
					rig.install(FarmingContent.treeFellerModule.get(), 1);
					rig.install(FarmingContent.cropHarvesterModule.get(), 1);
					rig.install(FarmingContent.rangeCard.get(), 1);
				})
				.thenWaitUntil(() -> rig.check(rig.stored(Items.OAK_LOG) >= 2, "not felling"))
				.thenExecute(() -> {
					var upgrades = rig.plane.getUpgrades();
					for (int slot = 0; slot < upgrades.size(); slot++) {
						if (upgrades.getStackInSlot(slot).is(FarmingContent.treeFellerModule.get())) {
							upgrades.setItemDirect(slot, ItemStack.EMPTY);
						}
					}
				})
				.thenIdle(80)
				.thenExecute(() -> {
					long stored = rig.stored(Items.OAK_LOG);
					long remaining = 0;
					for (int y = 2; y <= 7; y++) {
						if (helper.getBlockState(new BlockPos(2, y, 2)).is(Blocks.OAK_LOG)) {
							remaining++;
						}
					}
					rig.check(remaining >= 3, "felling did not stop: remaining " + remaining);
					rig.check(stored + remaining == 6, "stored " + stored + " + remaining " + remaining);
					rig.expect(2, 2, 3, Blocks.AIR);
					rig.check(rig.stored(Items.WHEAT) == 1, "wheat " + rig.stored(Items.WHEAT));
				})
				.thenSucceed();
	}

	/** Cutting power mid-fell pauses safely; restoring power resumes and finishes with exact drops. */
	static void powerCutMidFellResumesWithoutLossOrDupe(GameTestHelper helper) {
		helper.setBlock(CABLE.above(), AEBlocks.DRIVE.block());
		helper.setBlock(CABLE.above(2), AEBlocks.ENERGY_CELL.block());
		helper.getBlockEntity(CABLE.above(), DriveBlockEntity.class)
				.getInternalInventory().setItemDirect(0, AEItems.ITEM_CELL_64K.stack());
		EnergyCellBlockEntity cell = helper.getBlockEntity(CABLE.above(2), EnergyCellBlockEntity.class);
		cell.injectAEPower(2000.0, Actionable.MODULATE);

		BlockPos absCable = helper.absolutePos(CABLE);
		PartHelper.setPart(helper.getLevel(), absCable, null, null,
				AEParts.GLASS_CABLE.item(AEColor.TRANSPARENT));
		HarvestPlanePart plane = PartHelper.setPart(helper.getLevel(), absCable, Direction.EAST, null,
				FarmingContent.plane.get());

		BlockState natural = Blocks.OAK_LEAVES.defaultBlockState().setValue(LeavesBlock.DISTANCE, 1);
		for (int y = 2; y <= 6; y++) {
			helper.setBlock(new BlockPos(2, y, 2), Blocks.OAK_LOG);
		}
		for (BlockPos offset : List.of(new BlockPos(1, 6, 2), new BlockPos(3, 6, 2),
				new BlockPos(2, 6, 1), new BlockPos(2, 6, 3), new BlockPos(2, 7, 2))) {
			helper.setBlock(offset, natural);
		}

		long[] pausedWorldLogs = new long[1];
		helper.startSequence()
				.thenIdle(StockKeeperTests.BOOT_TICKS)
				.thenExecute(() -> plane.getUpgrades().addItems(
						FarmingContent.treeFellerModule.get().getDefaultInstance()))
				.thenWaitUntil(() -> {
					long stored = plane.getMainNode().getGrid().getStorageService().getInventory()
							.getAvailableStacks().get(AEItemKey.of(Items.OAK_LOG));
					StockKeeperTests.check(helper, stored >= 2, "waiting for 2 logs, got " + stored);
				})
				.thenExecute(() -> {
					var energy = plane.getMainNode().getGrid().getEnergyService();
					energy.extractAEPower(energy.getStoredPower(), Actionable.MODULATE, PowerMultiplier.ONE);
					helper.setBlock(CABLE.above(2), Blocks.AIR);
					pausedWorldLogs[0] = countWorldLogs(helper, 2, 2, 6, 2);
					StockKeeperTests.check(helper, pausedWorldLogs[0] >= 2,
							"expected remaining logs when cutting power, got " + pausedWorldLogs[0]);
				})
				.thenIdle(60)
				.thenExecute(() -> {
					long stillStanding = countWorldLogs(helper, 2, 2, 6, 2);
					StockKeeperTests.check(helper, stillStanding == pausedWorldLogs[0],
							"broke logs without power: was " + pausedWorldLogs[0] + ", now " + stillStanding);
					helper.setBlock(CABLE.above(2), AEBlocks.CREATIVE_ENERGY_CELL.block());
					plane.getUpgrades().addItems(AEItems.SPEED_CARD.stack(4));
				})
				.thenWaitUntil(() -> {
					for (int y = 2; y <= 7; y++) {
						StockKeeperTests.check(helper, helper.getBlockState(new BlockPos(2, y, 2)).isAir(),
								"tree not finished at y=" + y);
					}
				})
				.thenExecute(() -> {
					long logs = plane.getMainNode().getGrid().getStorageService().getInventory()
							.getAvailableStacks().get(AEItemKey.of(Items.OAK_LOG));
					StockKeeperTests.check(helper, logs == 5, "expected 5 logs, got " + logs);
					long loose = countEntities(helper.getLevel(),
							helper.absolutePos(new BlockPos(2, 4, 2)), 4, Items.OAK_LOG);
					StockKeeperTests.check(helper, loose == 0, "loose logs " + loose);
				})
				.thenSucceed();
	}

	private static long countWorldLogs(GameTestHelper helper, int x, int minY, int maxY, int z) {
		long count = 0;
		for (int y = minY; y <= maxY; y++) {
			if (helper.getBlockState(new BlockPos(x, y, z)).is(Blocks.OAK_LOG)) {
				count++;
			}
		}
		return count;
	}

	static long countEntities(ServerLevel level, BlockPos center, double radius, Item item) {
		long total = 0;
		for (ItemEntity entity : level.getEntitiesOfClass(ItemEntity.class, new AABB(center).inflate(radius))) {
			if (entity.getItem().is(item)) {
				total += entity.getItem().getCount();
			}
		}
		return total;
	}

	private FarmingLifecycleTests() {
	}
}
