package com.fiw.synapse.gametest;

import static com.fiw.synapse.gametest.StockKeeperTests.check;

import com.fiw.synapse.bus.BusContent;
import com.fiw.synapse.bus.PriorityBounds;
import com.fiw.synapse.bus.RuleExportBusPart;
import com.fiw.synapse.bus.RuleImportBusPart;
import com.fiw.synapse.bus.RuleStorageBusPart;
import com.fiw.synapse.core.filter.Rule;
import com.fiw.synapse.core.filter.RuleKind;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BaseContainerBlockEntity;

import appeng.api.config.Actionable;
import appeng.api.networking.security.IActionSource;
import appeng.api.parts.PartHelper;
import appeng.api.stacks.AEItemKey;
import appeng.api.storage.MEStorage;
import appeng.api.storage.StorageCells;
import appeng.blockentity.storage.DriveBlockEntity;
import appeng.core.definitions.AEBlocks;
import appeng.core.definitions.AEItems;

/** Edge cases for priority bounds: negative bounds, ordering, preferred storage, and non-positive amounts. */
final class EdgePriorityTests {
	private static final BlockPos DRIVE_LOW = new BlockPos(1, 1, 1);
	private static final BlockPos DRIVE_MID = new BlockPos(2, 1, 0);
	private static final BlockPos DRIVE_HIGH = new BlockPos(2, 2, 1);
	private static final AEItemKey IRON = AEItemKey.of(Items.IRON_INGOT);

	/**
	 * Negative import bound (>= -5) with drives at -10, -5, 0: fills 0 first, then -5, never -10.
	 * Also checks that BoundedStorage returns 0 (never negative) for non-positive amounts.
	 */
	static void negativeImportBoundAndOrder(GameTestHelper helper) {
		RuleImportBusPart bus = BusNetwork.build(helper, BusContent.importBus.get());
		DriveBlockEntity low = DriveBlockEntity.class.cast(TestCompat.at(helper, DRIVE_LOW));
		low.setPriority(-10);
		helper.setBlock(DRIVE_MID, AEBlocks.DRIVE.block());
		DriveBlockEntity mid = DriveBlockEntity.class.cast(TestCompat.at(helper, DRIVE_MID));
		mid.setPriority(-5);
		mid.getInternalInventory().setItemDirect(0, AEItems.ITEM_CELL_1K.stack());
		helper.setBlock(DRIVE_HIGH, AEBlocks.DRIVE.block());
		DriveBlockEntity high = DriveBlockEntity.class.cast(TestCompat.at(helper, DRIVE_HIGH));
		high.setPriority(0);
		high.getInternalInventory().setItemDirect(0, AEItems.ITEM_CELL_1K.stack());

		helper.startSequence()
				.thenIdle(BusNetwork.BOOT_TICKS)
				.thenExecute(() -> {
					check(helper, low.getMainNode().isOnline() && mid.getMainNode().isOnline()
							&& high.getMainNode().isOnline(), "all three drives must be online");
					MEStorage bounded = PriorityBounds.bounded(
							BusNetwork.grid(helper, bus).getStorageService().getInventory(), -5, true);
					long negInsert = bounded.insert(IRON, -5, Actionable.MODULATE, IActionSource.empty());
					check(helper, negInsert == 0, "BoundedStorage.insert(-5) returned " + negInsert);
					long negExtract = bounded.extract(IRON, -5, Actionable.MODULATE, IActionSource.empty());
					check(helper, negExtract == 0, "BoundedStorage.extract(-5) returned " + negExtract);

					BusNetwork.chest(helper).setItem(0, new ItemStack(Items.IRON_INGOT, 20));
					bus.getUpgrades().addItems(BusNetwork.filterCard(false, Rule.of(RuleKind.TAG, "#" + Loader.TAGS + ":ingots", true)));
					bus.setPriority(-5);
					bus.setBoundEnabled(true);
				})
				.thenWaitUntil(() -> check(helper, BusNetwork.inChest(helper, Items.IRON_INGOT) == 0,
						"first batch stayed"))
				.thenExecute(() -> {
					check(helper, cellCount(high) == 20 && cellCount(mid) == 0 && cellCount(low) == 0,
							"expected 20 in priority 0, got high=" + cellCount(high) + " mid=" + cellCount(mid));
					// Empty priority 0 drive: next batch must land in priority -5.
					high.getInternalInventory().setItemDirect(0, ItemStack.EMPTY);
					BusNetwork.chest(helper).setItem(0, new ItemStack(Items.IRON_INGOT, 15));
				})
				.thenWaitUntil(() -> check(helper, BusNetwork.inChest(helper, Items.IRON_INGOT) == 0,
						"second batch stayed"))
				.thenExecute(() -> {
					check(helper, cellCount(mid) == 15 && cellCount(low) == 0,
							"expected 15 in priority -5, got mid=" + cellCount(mid) + " low=" + cellCount(low));
					// Empty priority -5 drive: priority -10 is below bound, so chest must stay untouched.
					mid.getInternalInventory().setItemDirect(0, ItemStack.EMPTY);
					BusNetwork.chest(helper).setItem(0, new ItemStack(Items.IRON_INGOT, 10));
				})
				.thenIdle(40)
				.thenExecute(() -> {
					check(helper, BusNetwork.inChest(helper, Items.IRON_INGOT) == 10, "iron entered priority -10");
					check(helper, cellCount(low) == 0, "low drive received iron below bound");
				})
				.thenSucceed();
	}

	/**
	 * Negative export bound (<= -5) with 15 iron in each of drives -10, -5, 0 and Regulator N=20:
	 * drains all 15 from -10 first, then 5 from -5, and leaves priority 0 untouched.
	 */
	static void negativeExportBoundDrainsLowestFirst(GameTestHelper helper) {
		RuleExportBusPart bus = BusNetwork.build(helper, BusContent.exportBus.get());
		DriveBlockEntity low = DriveBlockEntity.class.cast(TestCompat.at(helper, DRIVE_LOW));
		low.setPriority(-10);
		StorageCells.getCellInventory(low.getInternalInventory().getStackInSlot(0), null)
				.insert(IRON, 15, Actionable.MODULATE, IActionSource.empty());

		helper.setBlock(DRIVE_MID, AEBlocks.DRIVE.block());
		DriveBlockEntity mid = DriveBlockEntity.class.cast(TestCompat.at(helper, DRIVE_MID));
		mid.setPriority(-5);
		ItemStack midCell = AEItems.ITEM_CELL_1K.stack();
		StorageCells.getCellInventory(midCell, null).insert(IRON, 15, Actionable.MODULATE, IActionSource.empty());
		mid.getInternalInventory().setItemDirect(0, midCell);

		helper.setBlock(DRIVE_HIGH, AEBlocks.DRIVE.block());
		DriveBlockEntity high = DriveBlockEntity.class.cast(TestCompat.at(helper, DRIVE_HIGH));
		high.setPriority(0);
		ItemStack highCell = AEItems.ITEM_CELL_1K.stack();
		StorageCells.getCellInventory(highCell, null).insert(IRON, 15, Actionable.MODULATE, IActionSource.empty());
		high.getInternalInventory().setItemDirect(0, highCell);

		helper.startSequence()
				.thenIdle(BusNetwork.BOOT_TICKS)
				.thenExecute(() -> {
					check(helper, low.getMainNode().isOnline() && mid.getMainNode().isOnline()
							&& high.getMainNode().isOnline(), "all three drives must be online");
					bus.getUpgrades().addItems(BusNetwork.filterCard(false, Rule.of(RuleKind.ITEM, "iron_ingot", true)));
					bus.getUpgrades().addItems(RegulatorTests.regulator(20));
					bus.setPriority(-5);
					bus.setBoundEnabled(true);
				})
				.thenWaitUntil(() -> check(helper, BusNetwork.inChest(helper, Items.IRON_INGOT) == 20,
						"iron in chest: " + BusNetwork.inChest(helper, Items.IRON_INGOT)))
				.thenIdle(20)
				.thenExecute(() -> {
					check(helper, cellCount(low) == 0, "priority -10 was not drained first: " + cellCount(low));
					check(helper, cellCount(mid) == 10, "priority -5 should have 10 left: " + cellCount(mid));
					check(helper, cellCount(high) == 15, "priority 0 above bound lost iron: " + cellCount(high));
				})
				.thenSucceed();
	}

	/**
	 * Inside a priority bound, BoundedStorage.insert must still prefer a partitioned Rule Storage Bus
	 * over an unpartitioned drive at the same priority, and a disabled bound must be ignored.
	 */
	static void preferredStorageAndDisabledBound(GameTestHelper helper) {
		RuleImportBusPart imp = BusNetwork.build(helper, BusContent.importBus.get());
		DriveBlockEntity drive = DriveBlockEntity.class.cast(TestCompat.at(helper, DRIVE_LOW));
		drive.setPriority(5);
		BlockPos storageChestPos = new BlockPos(2, 1, 0);
		helper.setBlock(storageChestPos, Blocks.CHEST);
		RuleStorageBusPart storageBus = PartHelper.setPart(helper.getLevel(), helper.absolutePos(BusNetwork.BUS),
				Direction.NORTH, null, BusContent.storageBus.get());
		check(helper, storageBus != null, "storage bus not placed");

		helper.startSequence()
				.thenIdle(BusNetwork.BOOT_TICKS)
				.thenExecute(() -> {
					storageBus.getUpgrades()
							.addItems(BusNetwork.filterCard(false, Rule.of(RuleKind.TAG, "#" + Loader.TAGS + ":ingots", true)));
					storageBus.setPriority(5);
					imp.getUpgrades().addItems(BusNetwork.filterCard(false, Rule.of(RuleKind.TAG, "#" + Loader.TAGS + ":ingots", true)));
					imp.setPriority(5);
					imp.setBoundEnabled(true);
				})
				.thenIdle(15)
				.thenExecute(() -> BusNetwork.chest(helper).setItem(0, new ItemStack(Items.IRON_INGOT, 20)))
				.thenWaitUntil(() -> check(helper, BusNetwork.inChest(helper, Items.IRON_INGOT) == 0,
						"iron not imported"))
				.thenExecute(() -> {
					int inPreferred = BaseContainerBlockEntity.class.cast(TestCompat.at(helper, storageChestPos))
							.countItem(Items.IRON_INGOT);
					check(helper, inPreferred == 20, "preferred storage chest got " + inPreferred);
					check(helper, cellCount(drive) == 0, "drive took iron before preferred storage");
					// Disabled bound (even set to 999) must be ignored.
					imp.setPriority(999);
					imp.setBoundEnabled(false);
					BusNetwork.chest(helper).setItem(0, new ItemStack(Items.GOLD_INGOT, 12));
				})
				.thenWaitUntil(() -> check(helper, BusNetwork.inChest(helper, Items.GOLD_INGOT) == 0,
						"disabled bound blocked import"))
				.thenSucceed();
	}

	private static long cellCount(DriveBlockEntity drive) {
		ItemStack stack = drive.getInternalInventory().getStackInSlot(0);
		if (stack.isEmpty()) {
			return 0;
		}
		var cell = StorageCells.getCellInventory(stack, null);
		return cell == null ? 0 : cell.getAvailableStacks().get(IRON);
	}

	private EdgePriorityTests() {
	}
}
