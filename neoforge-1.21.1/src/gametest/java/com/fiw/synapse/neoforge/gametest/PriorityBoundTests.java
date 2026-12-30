package com.fiw.synapse.neoforge.gametest;

import static com.fiw.synapse.neoforge.gametest.StockKeeperTests.check;

import com.fiw.synapse.bus.BusContent;
import com.fiw.synapse.bus.PriorityBounds;
import com.fiw.synapse.bus.RuleExportBusPart;
import com.fiw.synapse.bus.RuleImportBusPart;
import com.fiw.synapse.core.filter.Rule;
import com.fiw.synapse.core.filter.RuleKind;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import net.neoforged.fml.ModList;

import appeng.api.config.Actionable;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEItemKey;
import appeng.api.storage.StorageCells;
import appeng.blockentity.storage.DriveBlockEntity;
import appeng.core.definitions.AEBlocks;
import appeng.core.definitions.AEItems;

/** Priority bounds on the Rule Import and Export Buses, against the real AE2 jar. */
final class PriorityBoundTests {
	private static final BlockPos HIGH_DRIVE = new BlockPos(2, 1, 0);
	private static final AEItemKey IRON = AEItemKey.of(Items.IRON_INGOT);

	/** Fails when AE2's NetworkStorage field changes; a foreign AE2 version turns bounds off. */
	static void readsTheAe2Jar(GameTestHelper helper) {
		String version = ModList.get().getModContainerById("ae2").orElseThrow().getModInfo().getVersion().toString();
		check(helper, PriorityBounds.available(), "bounds are off: " + PriorityBounds.problem());
		PriorityBounds.init("27.0.0");
		boolean offForOtherVersion = !PriorityBounds.available() && PriorityBounds.problem() != null;
		PriorityBounds.init(version);
		check(helper, offForOtherVersion, "an unknown AE2 version did not turn bounds off");
		check(helper, PriorityBounds.available(), "bounds did not come back: " + PriorityBounds.problem());
		helper.succeed();
	}

	/** A second drive at priority 5 beside the cable; it starts without a cell. */
	private static DriveBlockEntity highDrive(GameTestHelper helper) {
		helper.setBlock(HIGH_DRIVE, AEBlocks.DRIVE.block());
		DriveBlockEntity drive = DriveBlockEntity.class.cast(helper.getBlockEntity(HIGH_DRIVE));
		drive.setPriority(5);
		return drive;
	}

	/**
	 * Bound "5 or higher": while the priority 5 drive has no cell nothing comes in (the negative
	 * case), although the priority 0 drive has room. Then a cell goes in and the iron follows.
	 */
	static void importStaysAtOrAboveTheBound(GameTestHelper helper) {
		RuleImportBusPart bus = BusNetwork.build(helper, BusContent.importBus.get());
		DriveBlockEntity high = highDrive(helper);
		helper.startSequence()
				.thenIdle(BusNetwork.BOOT_TICKS)
				.thenExecute(() -> {
					BusNetwork.chest(helper).setItem(0, new ItemStack(Items.IRON_INGOT, 20));
					bus.getUpgrades().addItems(BusNetwork.filterCard(false, Rule.of(RuleKind.TAG, "#c:ingots", true)));
					bus.setPriority(5);
					bus.setBoundEnabled(true);
				})
				.thenIdle(60)
				.thenExecute(() -> {
					check(helper, BusNetwork.inChest(helper, Items.IRON_INGOT) == 20, "iron went below the bound");
					high.getInternalInventory().setItemDirect(0, AEItems.ITEM_CELL_1K.stack());
				})
				.thenWaitUntil(() -> check(helper, BusNetwork.inChest(helper, Items.IRON_INGOT) == 0, "iron stayed"))
				.thenExecute(() -> {
					var cell = StorageCells.getCellInventory(high.getInternalInventory().getStackInSlot(0), null);
					check(helper, cell != null && cell.getAvailableStacks().get(IRON) == 20, "iron not in the high drive");
				})
				.thenSucceed();
	}

	/** Bound "0 or lower": 30 iron at priority 0 leave, 30 at priority 5 stay. */
	static void exportStaysAtOrBelowTheBound(GameTestHelper helper) {
		RuleExportBusPart bus = BusNetwork.build(helper, BusContent.exportBus.get());
		DriveBlockEntity high = highDrive(helper);
		ItemStack highCell = AEItems.ITEM_CELL_1K.stack();
		StorageCells.getCellInventory(highCell, null).insert(IRON, 30, Actionable.MODULATE, IActionSource.empty());
		high.getInternalInventory().setItemDirect(0, highCell);
		helper.startSequence()
				.thenIdle(BusNetwork.BOOT_TICKS)
				.thenExecute(() -> {
					DriveBlockEntity low = DriveBlockEntity.class.cast(helper.getBlockEntity(new BlockPos(1, 1, 1)));
					StorageCells.getCellInventory(low.getInternalInventory().getStackInSlot(0), null)
							.insert(IRON, 30, Actionable.MODULATE, IActionSource.empty());
					check(helper, BusNetwork.stored(helper, bus, IRON) == 60, "setup: " + BusNetwork.stored(helper, bus, IRON));
					bus.getUpgrades().addItems(BusNetwork.filterCard(false, Rule.of(RuleKind.ITEM, "iron_ingot", true)));
					bus.setPriority(0);
					bus.setBoundEnabled(true);
				})
				.thenWaitUntil(() -> check(helper, BusNetwork.inChest(helper, Items.IRON_INGOT) == 30,
						"iron in chest " + BusNetwork.inChest(helper, Items.IRON_INGOT)))
				.thenIdle(30)
				.thenExecute(() -> {
					check(helper, BusNetwork.inChest(helper, Items.IRON_INGOT) == 30, "iron above the bound left");
					var cell = StorageCells.getCellInventory(high.getInternalInventory().getStackInSlot(0), null);
					check(helper, cell.getAvailableStacks().get(IRON) == 30, "the high drive lost iron");
				})
				.thenSucceed();
	}

	private PriorityBoundTests() {
	}
}
