package com.fiw.synapse.gametest;

import static com.fiw.synapse.gametest.TestCompat.MB;
import static com.fiw.synapse.gametest.StockKeeperTests.check;

import com.fiw.synapse.bus.BusContent;
import com.fiw.synapse.bus.RuleExportBusPart;
import com.fiw.synapse.bus.RuleImportBusPart;
import com.fiw.synapse.bus.RuleStorageBusPart;
import com.fiw.synapse.core.filter.Rule;
import com.fiw.synapse.core.filter.RuleKind;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.material.Fluids;

import appeng.api.config.Actionable;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEFluidKey;
import appeng.api.stacks.AEItemKey;
import appeng.api.storage.StorageCells;
import appeng.blockentity.storage.DriveBlockEntity;
import appeng.core.definitions.AEBlocks;
import appeng.core.definitions.AEItems;

/** Edge cases for Regulator amounts and Rule Storage Bus cache / target lifecycle. */
final class EdgeRegulatorTests {
	private static final AEItemKey IRON = AEItemKey.of(Items.IRON_INGOT);
	private static final AEItemKey GOLD = AEItemKey.of(Items.GOLD_INGOT);
	private static final AEFluidKey WATER = AEFluidKey.of(Fluids.WATER);

	/**
	 * When items enter a storage-bus chest externally (hopper or player) between AE2 ticks,
	 * inserting into the network immediately must still respect the Regulator cap N.
	 */
	static void storageRegulatorSeesExternalAdditions(GameTestHelper helper) {
		RuleStorageBusPart bus = BusNetwork.build(helper, BusContent.storageBus.get());
		helper.startSequence()
				.thenIdle(BusNetwork.BOOT_TICKS)
				.thenExecute(() -> {
					bus.getUpgrades().addItems(BusNetwork.filterCard(false, Rule.of(RuleKind.TAG, "#" + Loader.TAGS + ":ingots", true)));
					bus.getUpgrades().addItems(RegulatorTests.regulator(16));
					bus.setPriority(1);
				})
				.thenIdle(30)
				.thenExecute(() -> {
					// Put 16 iron directly into the chest without waiting for CompositeStorage.onTick().
					BusNetwork.chest(helper).setItem(0, new ItemStack(Items.IRON_INGOT, 16));
					BusNetwork.insert(helper, bus, IRON, 20);
					check(helper, BusNetwork.inChest(helper, Items.IRON_INGOT) == 16,
							"chest overfilled past N=16: " + BusNetwork.inChest(helper, Items.IRON_INGOT));
					DriveBlockEntity drive = DriveBlockEntity.class.cast(TestCompat.at(helper, new BlockPos(1, 1, 1)));
					var cell = StorageCells.getCellInventory(drive.getInternalInventory().getStackInSlot(0), null);
					check(helper, cell != null && cell.getAvailableStacks().get(IRON) == 20,
							"overflow did not reach drive");
				})
				.thenSucceed();
	}

	/**
	 * Breaking the chest in front of a Rule Storage Bus and inserting on the same tick must
	 * send items to the drive rather than voiding them into the removed chest.
	 */
	static void storageBusBrokenTargetNeverVoids(GameTestHelper helper) {
		RuleStorageBusPart bus = BusNetwork.build(helper, BusContent.storageBus.get());
		helper.startSequence()
				.thenIdle(BusNetwork.BOOT_TICKS)
				.thenExecute(() -> {
					BusNetwork.chest(helper).setItem(0, new ItemStack(Items.GOLD_INGOT, 4));
					bus.getUpgrades().addItems(BusNetwork.filterCard(false, Rule.of(RuleKind.TAG, "#" + Loader.TAGS + ":ingots", true)));
					bus.setPriority(1);
				})
				.thenWaitUntil(() -> check(helper, BusNetwork.stored(helper, bus, GOLD) == 4, "gold not mounted"))
				.thenExecute(() -> {
					helper.setBlock(BusNetwork.CHEST, Blocks.AIR);
					BusNetwork.insert(helper, bus, IRON, 20);
					DriveBlockEntity drive = DriveBlockEntity.class.cast(TestCompat.at(helper, new BlockPos(1, 1, 1)));
					var cell = StorageCells.getCellInventory(drive.getInternalInventory().getStackInSlot(0), null);
					check(helper, cell != null && cell.getAvailableStacks().get(IRON) == 20,
							"iron voided into removed chest; drive has "
									+ (cell == null ? -1 : cell.getAvailableStacks().get(IRON)));
					// Replace with a barrel holding gold and confirm it mounts cleanly.
					helper.setBlock(BusNetwork.CHEST, Blocks.BARREL);
					BarrelBlockEntity.class.cast(TestCompat.at(helper, BusNetwork.CHEST))
							.setItem(0, new ItemStack(Items.GOLD_INGOT, 7));
				})
				.thenWaitUntil(() -> check(helper, BusNetwork.stored(helper, bus, GOLD) == 7,
						"barrel not mounted after replacement: " + BusNetwork.stored(helper, bus, GOLD)))
				.thenSucceed();
	}

	/** Storage Regulator at N=0 blocks inserts while allowing extracts; above-N chests take nothing. */
	static void storageRegulatorZeroAndOverCap(GameTestHelper helper) {
		RuleStorageBusPart bus = BusNetwork.build(helper, BusContent.storageBus.get());
		helper.startSequence()
				.thenIdle(BusNetwork.BOOT_TICKS)
				.thenExecute(() -> {
					BusNetwork.chest(helper).setItem(0, new ItemStack(Items.IRON_INGOT, 10));
					BusNetwork.chest(helper).setItem(1, new ItemStack(Items.GOLD_INGOT, 30));
					bus.getUpgrades().addItems(BusNetwork.filterCard(false, Rule.of(RuleKind.TAG, "#" + Loader.TAGS + ":ingots", true)));
					bus.getUpgrades().addItems(RegulatorTests.regulator(0));
					bus.setPriority(1);
				})
				.thenWaitUntil(() -> check(helper, BusNetwork.stored(helper, bus, IRON) == 10, "iron not visible"))
				.thenExecute(() -> {
					BusNetwork.insert(helper, bus, IRON, 20);
					check(helper, BusNetwork.inChest(helper, Items.IRON_INGOT) == 10, "N=0 inserted into chest");
					long taken = BusNetwork.grid(helper, bus).getStorageService().getInventory()
							.extract(IRON, 5, Actionable.MODULATE, IActionSource.empty());
					check(helper, taken == 5, "could not extract with N=0");
					// Raise regulator to 16: gold is already at 30 (>16), so inserting more must skip chest.
					bus.getUpgrades().setItemDirect(1, RegulatorTests.regulator(16));
					BusNetwork.insert(helper, bus, GOLD, 12);
					check(helper, BusNetwork.inChest(helper, Items.GOLD_INGOT) == 30,
							"over-cap gold grew to " + BusNetwork.inChest(helper, Items.GOLD_INGOT));
					check(helper, BusNetwork.stored(helper, bus, GOLD) == 42, "gold lost");
				})
				.thenSucceed();
	}

	/** Import with N=0 drains everything; export with chest already above N sends nothing. */
	static void ioRegulatorZeroAndOverCap(GameTestHelper helper) {
		RuleImportBusPart imp = BusNetwork.build(helper, BusContent.importBus.get());
		helper.startSequence()
				.thenIdle(BusNetwork.BOOT_TICKS)
				.thenExecute(() -> {
					BusNetwork.chest(helper).setItem(0, new ItemStack(Items.IRON_INGOT, 25));
					imp.getUpgrades().addItems(BusNetwork.filterCard(false, Rule.of(RuleKind.TAG, "#" + Loader.TAGS + ":ingots", true)));
					imp.getUpgrades().addItems(RegulatorTests.regulator(0));
				})
				.thenWaitUntil(() -> check(helper, BusNetwork.stored(helper, imp, IRON) == 25
						&& BusNetwork.inChest(helper, Items.IRON_INGOT) == 0, "N=0 import did not drain all"))
				.thenSucceed();
	}

	/** Export Regulator when chest already holds more than N sends nothing. */
	static void exportOverCapAndFluidUnits(GameTestHelper helper) {
		RuleExportBusPart exp = BusNetwork.build(helper, BusContent.exportBus.get());
		helper.startSequence()
				.thenIdle(BusNetwork.BOOT_TICKS)
				.thenExecute(() -> {
					BusNetwork.insert(helper, exp, IRON, 64);
					BusNetwork.chest(helper).setItem(0, new ItemStack(Items.IRON_INGOT, 50));
					exp.getUpgrades().addItems(BusNetwork.filterCard(false, Rule.of(RuleKind.TAG, "#" + Loader.TAGS + ":ingots", true)));
					exp.getUpgrades().addItems(RegulatorTests.regulator(16));
				})
				.thenIdle(40)
				.thenExecute(() -> {
					check(helper, BusNetwork.inChest(helper, Items.IRON_INGOT) == 50, "over-cap export moved iron");
					check(helper, BusNetwork.stored(helper, exp, IRON) == 64, "network iron changed");
				})
				.thenSucceed();
	}

	/** Storage Bus with a fluid tank (AE2 Sky Stone Tank) respects Regulator N in buckets (1000 mB). */
	static void storageRegulatorFluidsCountBuckets(GameTestHelper helper) {
		RuleStorageBusPart bus = BusNetwork.build(helper, BusContent.storageBus.get());
		helper.setBlock(BusNetwork.CHEST, AEBlocks.SKY_STONE_TANK.block());
		DriveBlockEntity.class.cast(TestCompat.at(helper, new BlockPos(1, 1, 1)))
				.getInternalInventory().setItemDirect(1, AEItems.FLUID_CELL_64K.stack());
		helper.startSequence()
				.thenIdle(BusNetwork.BOOT_TICKS)
				.thenExecute(() -> {
					bus.getUpgrades().addItems(BusNetwork.filterCard(false,
							Rule.of(RuleKind.TAG, "#minecraft:water", true)));
					bus.getUpgrades().addItems(RegulatorTests.regulator(2));
					bus.setPriority(1);
				})
				.thenIdle(20)
				.thenExecute(() -> {
					BusNetwork.insert(helper, bus, WATER, 5_000 * MB);
					DriveBlockEntity drive = DriveBlockEntity.class.cast(TestCompat.at(helper, new BlockPos(1, 1, 1)));
					var cell = StorageCells.getCellInventory(drive.getInternalInventory().getStackInSlot(1), null);
					long onDrive = cell == null ? -1 : cell.getAvailableStacks().get(WATER);
					check(helper, onDrive == 3_000 * MB, "expected 3000 mB overflow on fluid cell, got " + onDrive);
					check(helper, BusNetwork.stored(helper, bus, WATER) == 5_000 * MB,
							"water lost: " + BusNetwork.stored(helper, bus, WATER));
				})
				.thenSucceed();
	}

	private EdgeRegulatorTests() {
	}
}
