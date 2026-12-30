package com.fiw.synapse.neoforge.gametest;

import java.util.List;

import com.fiw.synapse.farming.FarmingContent;
import com.fiw.synapse.farming.HarvestPlanePart;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;

import appeng.api.config.Actionable;
import appeng.api.networking.security.IActionSource;
import appeng.api.parts.PartHelper;
import appeng.api.stacks.AEItemKey;
import appeng.api.util.AEColor;
import appeng.blockentity.storage.DriveBlockEntity;
import appeng.core.definitions.AEBlocks;
import appeng.core.definitions.AEItems;
import appeng.core.definitions.AEParts;

/** Storage-cap and chunk-boundary invariants for the Harvesting Plane. */
final class FarmingBoundaryTests {
	/** Full 1k cell blocks all harvesting; 62/63 type cell never loses or duplicates drops. */
	static void fullAndTypeLimitedCellConserveDrops(GameTestHelper helper) {
		FarmingTestRig rig = new FarmingTestRig(helper, new BlockPos(2, 3, 2), Direction.DOWN, false);
		var drive = DriveBlockEntity.class.cast(helper.getBlockEntity(new BlockPos(2, 4, 2)));
		drive.getInternalInventory().setItemDirect(0, AEItems.ITEM_CELL_1K.stack());
		BlockState farmland = FarmingTestRig.farmland();
		rig.set(2, 1, 2, farmland);
		rig.set(3, 1, 2, farmland);
		rig.set(2, 2, 2, ((CropBlock) Blocks.WHEAT).getStateForAge(7));
		rig.set(3, 2, 2, ((CropBlock) Blocks.WHEAT).getStateForAge(7));

		helper.startSequence()
				.thenIdle(StockKeeperTests.BOOT_TICKS)
				.thenExecute(() -> {
					var inv = rig.plane.getMainNode().getGrid().getStorageService().getInventory();
					IActionSource src = IActionSource.ofMachine(rig.plane);
					// Fill 62 distinct item types (1 type slot left out of 63) excluding wheat and seeds.
					int types = 0;
					for (Item item : BuiltInRegistries.ITEM) {
						if (item == Items.AIR || item == Items.WHEAT || item == Items.WHEAT_SEEDS) {
							continue;
						}
						if (inv.insert(AEItemKey.of(item), 1, Actionable.MODULATE, src) == 1) {
							types++;
							if (types == 62) {
								break;
							}
						}
					}
					rig.check(types == 62, "only filled " + types + " types");
					rig.install(FarmingContent.cropHarvesterModule.get(), 1);
					rig.install(FarmingContent.rangeCard.get(), 1);
					rig.install(AEItems.SPEED_CARD.asItem(), 4);
				})
				.thenIdle(100)
				.thenExecute(() -> {
					// At most one wheat can take slot 63; the second wheat stays untouched once 63/63 full.
					long broken = (helper.getBlockState(new BlockPos(2, 2, 2)).isAir() ? 1 : 0)
							+ (helper.getBlockState(new BlockPos(3, 2, 2)).isAir() ? 1 : 0);
					rig.check(broken == 1, "expected 1 wheat broken to fill slot 63, got " + broken);
					long wheatTotal = rig.stored(Items.WHEAT) + FarmingLifecycleTests.countEntities(helper.getLevel(),
							helper.absolutePos(new BlockPos(2, 2, 2)), 3, Items.WHEAT);
					rig.check(wheatTotal == 1, "wheat conservation failed: " + wheatTotal);
				})
				.thenSucceed();
	}

	/**
	 * A plane in a ticking chunk whose 4-Range-Card area and TreeScanner reach across a full chunk
	 * right up to an unloaded chunk border must fell the border tree without loading the neighbour.
	 */
	static void neverLoadsUnloadedChunk(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		int cx = 2000;
		int cz = 2000;
		while (level.getChunkSource().hasChunk(cx, cz) || level.getChunkSource().hasChunk(cx + 1, cz)
				|| level.getChunkSource().hasChunk(cx + 2, cz) || level.getChunkSource().hasChunk(cx + 3, cz)) {
			cx += 8;
		}
		ChunkPos anchor = new ChunkPos(cx, cz);
		level.getChunkSource().addRegionTicket(TicketType.FORCED, anchor, 1, anchor);
		level.getChunk(cx, cz);
		int edgeChunkX = cx;
		while (level.getChunkSource().hasChunk(edgeChunkX + 1, cz)) {
			edgeChunkX++;
		}
		int unloadedChunkX = edgeChunkX + 1;
		StockKeeperTests.check(helper, !level.getChunkSource().hasChunk(unloadedChunkX, cz),
				"neighbour chunk already loaded");

		// Place the plane at the eastern edge of ticking chunk (edgeChunkX - 1), facing EAST.
		// With 4 Range Cards (depth 0..8), its area reaches x = edgeChunkX * 16 + 8.
		int edgeMinX = edgeChunkX << 4;
		int edgeMaxX = edgeMinX + 15;
		int baseY = 64;
		int baseZ = (cz << 4) + 8;
		BlockPos cablePos = new BlockPos(edgeMinX - 1, baseY, baseZ);
		level.setBlock(cablePos.above(), AEBlocks.DRIVE.block().defaultBlockState(), Block.UPDATE_ALL);
		level.setBlock(cablePos.above(2), AEBlocks.CREATIVE_ENERGY_CELL.block().defaultBlockState(), Block.UPDATE_ALL);
		((DriveBlockEntity) level.getBlockEntity(cablePos.above()))
				.getInternalInventory().setItemDirect(0, AEItems.ITEM_CELL_64K.stack());
		PartHelper.setPart(level, cablePos, null, null, AEParts.GLASS_CABLE.item(AEColor.TRANSPARENT));
		HarvestPlanePart plane = PartHelper.setPart(level, cablePos, Direction.EAST, null, FarmingContent.plane.get());

		// A diagonal oak tree starting at edgeMinX + 8 (inside 4-Range-Card area) and reaching
		// edgeMaxX (dx = 7 <= MAX_SPREAD), with leaves on edgeMaxX right against unloadedChunkX.
		// Place without neighbor updates so test setup itself does not load unloadedChunkX.
		int silent = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;
		BlockState natural = Blocks.OAK_LEAVES.defaultBlockState().setValue(LeavesBlock.DISTANCE, 1);
		for (int i = 0; i < 8; i++) {
			level.setBlock(new BlockPos(edgeMinX + 8 + i, baseY + i, baseZ),
					Blocks.OAK_LOG.defaultBlockState(), silent);
		}
		for (BlockPos leaf : List.of(
				new BlockPos(edgeMaxX - 1, baseY + 7, baseZ),
				new BlockPos(edgeMaxX, baseY + 7, baseZ - 1),
				new BlockPos(edgeMaxX, baseY + 7, baseZ + 1),
				new BlockPos(edgeMaxX, baseY + 8, baseZ))) {
			level.setBlock(leaf, natural, silent);
		}
		// Also place a safe mature wheat inside edgeChunkX to prove the plane actively ran.
		BlockPos safeCrop = new BlockPos(edgeMinX + 4, baseY, baseZ + 2);
		level.setBlock(safeCrop.below(), FarmingTestRig.farmland(),
				silent);
		level.setBlock(safeCrop, ((CropBlock) Blocks.WHEAT).getStateForAge(7), silent);
		StockKeeperTests.check(helper, !level.getChunkSource().hasChunk(unloadedChunkX, cz),
				"test setup loaded neighbour chunk");

		int finalEdgeChunkX = edgeChunkX;
		helper.startSequence()
				.thenIdle(StockKeeperTests.BOOT_TICKS)
				.thenExecute(() -> {
					plane.getUpgrades().addItems(FarmingContent.treeFellerModule.get().getDefaultInstance());
					plane.getUpgrades().addItems(FarmingContent.cropHarvesterModule.get().getDefaultInstance());
					plane.getUpgrades().addItems(new ItemStack(FarmingContent.rangeCard.get(), 4));
				})
				.thenWaitUntil(() -> {
					var grid = plane.getMainNode().getGrid();
					StockKeeperTests.check(helper, grid != null && plane.isActive(), "plane never activated");
					long wheat = grid.getStorageService().getInventory()
							.getAvailableStacks().get(AEItemKey.of(Items.WHEAT));
					StockKeeperTests.check(helper, wheat == 1, "safe crop wheat " + wheat);
				})
				.thenIdle(80)
				.thenExecute(() -> {
					boolean loadedNeighbour = level.getChunkSource().hasChunk(unloadedChunkX, cz);
					long logs = plane.getMainNode().getGrid().getStorageService().getInventory()
							.getAvailableStacks().get(AEItemKey.of(Items.OAK_LOG));
					level.removeBlock(cablePos.above(2), false);
					level.removeBlock(cablePos.above(), false);
					level.removeBlock(cablePos, false);
					level.getChunkSource().removeRegionTicket(TicketType.FORCED, anchor, 1, anchor);
					StockKeeperTests.check(helper, !loadedNeighbour,
							"neighbour chunk (" + unloadedChunkX + ", " + cz + ") was loaded from edge chunk "
									+ finalEdgeChunkX);
					StockKeeperTests.check(helper, logs == 0,
							"border tree touching unloaded chunk was felled: " + logs);
				})
				.thenSucceed();
	}

	private FarmingBoundaryTests() {
	}
}
