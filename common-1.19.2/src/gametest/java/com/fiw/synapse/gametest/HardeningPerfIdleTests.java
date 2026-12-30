package com.fiw.synapse.gametest;

import com.fiw.synapse.encrypted.CellSlots;
import static com.fiw.synapse.gametest.StockKeeperTests.check;

import com.fiw.synapse.encrypted.CellBinder;
import com.fiw.synapse.encrypted.EncryptedCellInventory;
import com.fiw.synapse.encrypted.EncryptedCellItem;
import com.fiw.synapse.farming.FarmingContent;
import com.fiw.synapse.farming.HarvestPlanePart;
import com.fiw.synapse.security.NetworkGuard;
import com.fiw.synapse.security.NetworkGuardService;
import com.fiw.synapse.security.SecurityContent;
import com.fiw.synapse.security.SecurityStationBlockEntity;
import com.fiw.synapse.stock.CompressionRecipes;
import com.fiw.synapse.stock.StockContent;
import com.fiw.synapse.stock.StockKeeperBlockEntity;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;

import appeng.api.networking.ticking.TickRateModulation;
import appeng.api.parts.PartHelper;
import appeng.api.stacks.AEItemKey;
import appeng.api.storage.StorageCells;
import appeng.api.util.AEColor;
import appeng.blockentity.storage.DriveBlockEntity;
import appeng.core.definitions.AEBlocks;
import appeng.core.definitions.AEItems;
import appeng.core.definitions.AEParts;

/** Idle-work performance tests: Stock Keeper recipe cache/sleep, CellBinder and Harvesting Plane. */
final class HardeningPerfIdleTests {
	private static final int BOOT_TICKS = 45;
	private static final Item[] NINE_ITEMS = {
			Items.IRON_INGOT, Items.GOLD_INGOT, Items.COAL, Items.DIAMOND, Items.REDSTONE,
			Items.EMERALD, Items.COPPER_INGOT, Items.LAPIS_LAZULI, Items.WHEAT
	};

	private HardeningPerfIdleTests() {
	}

	/**
	 * A Stock Keeper with 9 rules must not re-run Crafting recipe lookups every interval while idle,
	 * and a Stock Keeper with 0 rules must return SLEEP until a rule is added.
	 */
	static void stockKeeperIdleAndSleep(GameTestHelper helper) {
		BlockPos cellPos = new BlockPos(0, 1, 1);
		BlockPos fullPos = new BlockPos(1, 1, 1);
		BlockPos emptyPos = new BlockPos(2, 1, 1);
		helper.setBlock(cellPos, AEBlocks.CREATIVE_ENERGY_CELL.block());
		helper.setBlock(fullPos, StockContent.block.get());
		helper.setBlock(emptyPos, StockContent.block.get());

		StockKeeperBlockEntity full = StockKeeperBlockEntity.class.cast(TestCompat.at(helper, fullPos));
		for (int i = 0; i < NINE_ITEMS.length; i++) {
			full.setRuleItem(i, AEItemKey.of(NINE_ITEMS[i]));
		}
		long[] beforeIdle = new long[1];

		helper.startSequence()
				.thenIdle(BOOT_TICKS + 25)
				.thenExecute(() -> {
					StockKeeperBlockEntity empty = StockKeeperBlockEntity.class.cast(TestCompat.at(helper, emptyPos));
					check(helper, full.node().isActive() && empty.node().isActive(), "stock keepers not active");
					TickRateModulation emptyMod = empty.tickingRequest(empty.node().getNode(), 20);
					check(helper, emptyMod == TickRateModulation.SLEEP,
							"empty Stock Keeper should SLEEP when idle, got " + emptyMod);

					// Adding a rule wakes the empty keeper out of SLEEP.
					empty.setRuleItem(0, AEItemKey.of(Items.IRON_INGOT));
					TickRateModulation awakeMod = empty.tickingRequest(empty.node().getNode(), 20);
					check(helper, awakeMod != TickRateModulation.SLEEP,
							"Stock Keeper with a rule should not SLEEP, got " + awakeMod);

					beforeIdle[0] = full.formRefreshCount();
				})
				.thenIdle(80)
				.thenExecute(() -> {
					long delta = full.formRefreshCount() - beforeIdle[0];
					check(helper, delta == 0,
							"idle Stock Keeper refreshed compression forms " + delta + " times in 80 ticks");
					// A recipe reload invalidates the cached forms cleanly on the next rule pass.
					CompressionRecipes.recipesChanged();
					full.runRules();
					check(helper, full.formRefreshCount() == beforeIdle[0] + 1,
							"Stock Keeper did not refresh forms after recipe reload");
				})
				.thenSucceed();
	}

	/**
	 * A guarded network with drives must not scan every drive slot on every server tick while idle,
	 * yet inserting a new unbound Encrypted Storage Cell must bind and unlock it promptly.
	 */
	static void cellBinderNoIdleScans(GameTestHelper helper) {
		ServerPlayer owner = SecurityNetwork.player(helper, "PerfOwner");
		helper.setBlock(new BlockPos(0, 1, 1), AEBlocks.CREATIVE_ENERGY_CELL.block());
		helper.setBlock(new BlockPos(1, 1, 1), SecurityContent.block.get());
		SecurityStationBlockEntity station = SecurityStationBlockEntity.class.cast(TestCompat.at(helper, new BlockPos(1, 1, 1)));
		station.placedBy(owner);

		BlockPos[] drivePos = {
				new BlockPos(2, 1, 1), new BlockPos(3, 1, 1), new BlockPos(2, 1, 2), new BlockPos(3, 1, 2)
		};
		for (BlockPos pos : drivePos) {
			helper.setBlock(pos, AEBlocks.DRIVE.block());
		}
		ItemStack cell1 = EncryptedCellItem.seal(AEItems.ITEM_CELL_64K.stack());
		DriveBlockEntity.class.cast(TestCompat.at(helper, drivePos[0])).getInternalInventory().setItemDirect(0, cell1);
		long[] beforeIdle = new long[1];
		long[] opened = new long[1];

		helper.startSequence()
				.thenIdle(BOOT_TICKS)
				.thenExecute(() -> {
					DriveBlockEntity d0 = DriveBlockEntity.class.cast(TestCompat.at(helper, drivePos[0]));
					check(helper, CellSlots.cell(d0, 0) instanceof EncryptedCellInventory inv && inv.isUnlocked(),
							"initial encrypted cell did not bind and unlock");
					NetworkGuardService guard = (NetworkGuardService) NetworkGuard.of(station.node().getGrid());
					beforeIdle[0] = guard.cellBindScans();
					opened[0] = CellBinder.generation();
					// A tooltip or an IO Port looks into a cell without a drive: no reason to scan.
					StorageCells.getCellInventory(cell1.copy(), null);
					check(helper, CellBinder.generation() == opened[0], "looking into a cell asks for a scan");
				})
				.thenIdle(40)
				.thenExecute(() -> {
					NetworkGuardService guard = (NetworkGuardService) NetworkGuard.of(station.node().getGrid());
					long delta = guard.cellBindScans() - beforeIdle[0];
					// Tests beside this one may put encrypted cells in drives, and each such cell allows one scan.
					long allowed = (CellBinder.generation() - opened[0]) * drivePos.length;
					check(helper, delta <= allowed, "CellBinder scanned drives " + delta + " times during 40 idle ticks");
					// Inserting a brand-new encrypted cell triggers binding on the next tick.
					ItemStack cell2 = EncryptedCellItem.seal(AEItems.ITEM_CELL_64K.stack());
					DriveBlockEntity.class.cast(TestCompat.at(helper, drivePos[1])).getInternalInventory().setItemDirect(0, cell2);
				})
				.thenIdle(5)
				.thenExecute(() -> {
					DriveBlockEntity d1 = DriveBlockEntity.class.cast(TestCompat.at(helper, drivePos[1]));
					check(helper, CellSlots.cell(d1, 0) instanceof EncryptedCellInventory inv && inv.isUnlocked(),
							"newly inserted encrypted cell was not bound and unlocked");
				})
				.thenSucceed();
	}

	/**
	 * A Harvesting Plane with no modules must SLEEP, and one with a Tree Feller facing a wooden
	 * cabin must not re-run a full TreeScanner BFS every second while idle, yet still fells a real tree.
	 */
	static void harvestPlaneSleepAndCabin(GameTestHelper helper) {
		BlockPos cellPos = new BlockPos(0, 1, 2);
		BlockPos drivePos = new BlockPos(1, 1, 2);
		BlockPos cablePos = new BlockPos(2, 1, 2);
		helper.setBlock(cellPos, AEBlocks.CREATIVE_ENERGY_CELL.block());
		helper.setBlock(drivePos, AEBlocks.DRIVE.block());
		DriveBlockEntity.class.cast(TestCompat.at(helper, drivePos)).getInternalInventory()
				.setItemDirect(0, AEItems.ITEM_CELL_64K.stack());
		PartHelper.setPart(helper.getLevel(), helper.absolutePos(cablePos), null, null,
				AEParts.GLASS_CABLE.item(AEColor.LIME));
		HarvestPlanePart plane = PartHelper.setPart(helper.getLevel(), helper.absolutePos(cablePos), Direction.EAST,
				null, FarmingContent.plane.get());
		check(helper, plane != null, "plane not placed");

		// 16-log oak cabin (2x2x4, no leaves) in front of the plane (x=3..4, y=1..4, z=2..3).
		for (int x = 3; x <= 4; x++) {
			for (int z = 2; z <= 3; z++) {
				for (int y = 1; y <= 4; y++) {
					helper.setBlock(new BlockPos(x, y, z), Blocks.OAK_LOG);
				}
			}
		}
		long[] beforeIdle = new long[1];

		helper.startSequence()
				.thenIdle(BOOT_TICKS)
				.thenExecute(() -> {
					check(helper, plane.isActive(), "plane not active");
					TickRateModulation noMod = plane.tickingRequest(plane.getMainNode().getNode(), 20);
					check(helper, noMod == TickRateModulation.SLEEP,
							"Harvesting Plane without modules should SLEEP, got " + noMod);
					plane.getUpgrades().addItems(new ItemStack(FarmingContent.treeFellerModule.get()));
					plane.getUpgrades().addItems(new ItemStack(FarmingContent.rangeCard.get(), 2));
				})
				.thenIdle(50)
				.thenExecute(() -> {
					beforeIdle[0] = plane.treeScanCount();
					check(helper, beforeIdle[0] >= 1, "plane never scanned the cabin initially");
				})
				.thenIdle(80)
				.thenExecute(() -> {
					long delta = plane.treeScanCount() - beforeIdle[0];
					check(helper, delta == 0,
							"Harvesting Plane re-scanned rejected cabin " + delta + " times in 80 idle ticks");
					// Place a valid mini-tree inside the 5x5 area (at x=3, z=0) and verify it is felled.
					BlockPos trunk = new BlockPos(3, 1, 0);
					helper.setBlock(trunk, Blocks.OAK_LOG);
					var naturalLeaf = Blocks.OAK_LEAVES.defaultBlockState()
							.setValue(LeavesBlock.PERSISTENT, false)
							.setValue(LeavesBlock.DISTANCE, 1);
					helper.setBlock(trunk.above(), naturalLeaf);
					helper.setBlock(trunk.north(), naturalLeaf);
					helper.setBlock(trunk.east(), naturalLeaf);
					helper.setBlock(trunk.west(), naturalLeaf);
				})
				.thenWaitUntil(() -> check(helper, helper.getBlockState(new BlockPos(3, 1, 0)).isAir(),
						"valid tree beside rejected cabin was not felled"))
				.thenSucceed();
	}
}
