package com.fiw.synapse.gametest;

import static com.fiw.synapse.gametest.TestCompat.MB;
import java.util.List;

import com.fiw.synapse.core.emitter.EmitterKind;
import com.fiw.synapse.emitter.AnalogLevelEmitterPart;
import com.fiw.synapse.emitter.EmitterContent;
import com.fiw.synapse.grid.PartTarget;
import com.fiw.synapse.terminal.EmitterCollector;
import com.fiw.synapse.terminal.EmitterEditPayload;
import com.fiw.synapse.terminal.EmitterEntry;
import com.fiw.synapse.terminal.EmitterTerminalMenu;
import com.fiw.synapse.terminal.EmitterTerminalPart;
import com.fiw.synapse.terminal.TerminalContent;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.Fluids;

import appeng.api.config.Actionable;
import appeng.api.networking.IGrid;
import appeng.api.networking.security.IActionSource;
import appeng.api.parts.IPartItem;
import appeng.api.parts.PartHelper;
import appeng.api.stacks.AEFluidKey;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.GenericStack;
import appeng.api.util.AEColor;
import appeng.blockentity.storage.DriveBlockEntity;
import appeng.core.definitions.AEBlocks;
import appeng.core.definitions.AEItems;
import appeng.core.definitions.AEParts;
import appeng.parts.automation.EnergyLevelEmitterPart;
import appeng.parts.automation.StorageLevelEmitterPart;

/** Server game tests for the ME Emitter Terminal. */
final class EmitterTerminalTests {
	private static final int BOOT_TICKS = 60;

	private EmitterTerminalTests() {
	}

	/** Lists all three emitter kinds on the same network and ignores emitters on another network. */
	static void listsAndIsolates(GameTestHelper helper) {
		Rig rig = buildRig(helper);
		helper.runAfterDelay(BOOT_TICKS, () -> {
			IGrid grid = activeGrid(helper, rig.terminal);
			List<EmitterEntry> entries = EmitterCollector.collect(grid);
			check(helper, entries.size() == 3, "expected 3 emitters on network A, got " + entries.size());
			check(helper, entries.stream().anyMatch(e -> e.kind() == EmitterKind.STORAGE), "missing storage emitter");
			check(helper, entries.stream().anyMatch(e -> e.kind() == EmitterKind.ENERGY), "missing energy emitter");
			check(helper, entries.stream().anyMatch(e -> e.kind() == EmitterKind.ANALOG), "missing analog emitter");
			BlockPos foreignPos = rig.foreignEmitter.getBlockEntity().getBlockPos();
			check(helper, entries.stream().noneMatch(e -> e.target().pos().equals(foreignPos)),
					"foreign emitter leaked into network A list");
			helper.succeed();
		});
	}

	/** Renames, updates thresholds individually and in bulk, and rejects edits to another network. */
	static void renameAndBulkEdit(GameTestHelper helper) {
		Rig rig = buildRig(helper);
		helper.runAfterDelay(BOOT_TICKS, () -> {
			IGrid grid = activeGrid(helper, rig.terminal);
			AEItemKey iron = AEItemKey.of(Items.IRON_INGOT);
			rig.storage.getConfig().setStack(0, new GenericStack(iron, 1));
			rig.analog.getConfig().setStack(0, new GenericStack(iron, 1));
			grid.getStorageService().getInventory().insert(iron, 64, Actionable.MODULATE, IActionSource.empty());
		});
		helper.runAfterDelay(BOOT_TICKS + 5, () -> {
			activeGrid(helper, rig.terminal);
			var player = TestCompat.player(helper, GameType.SURVIVAL);
			var menu = new EmitterTerminalMenu(TerminalContent.emitterMenu.get(), 1,
					player.getInventory(), rig.terminal);

			check(helper, menu.rename(PartTarget.of(rig.storage), "Iron Gate"), "rename failed");
			check(helper, rig.storage.hasCustomInventoryName()
					&& "Iron Gate".equals(rig.storage.getCustomInventoryName().getString()), "custom name did not stick");

			check(helper, menu.setThreshold(PartTarget.of(rig.storage), 50, 0), "setThreshold failed");
			check(helper, rig.storage.getReportingValue() == 50, "storage threshold not 50");
			check(helper, rig.storage.isProvidingStrongPower() == 15, "storage emitter should emit at 64 >= 50");

			check(helper, menu.setThreshold(PartTarget.of(rig.storage), 100, 0), "raise threshold failed");
			check(helper, rig.storage.isProvidingStrongPower() == 0, "storage emitter should stop at 64 < 100");

			check(helper, menu.setThreshold(PartTarget.of(rig.analog), 10, 128), "analog bounds failed");
			check(helper, rig.analog.lower() == 10 && rig.analog.upper() == 128, "analog bounds mismatch");

			var dim = helper.getLevel().dimension();
			int changed = menu.bulkSetThreshold(List.of(
					PartTarget.of(rig.storage),
					PartTarget.of(rig.analog),
					PartTarget.of(rig.foreignEmitter)), 250);
			check(helper, changed == 2, "expected 2 local emitters updated in bulk, got " + changed);
			check(helper, rig.storage.getReportingValue() == 250, "bulk did not update storage emitter");
			check(helper, rig.analog.upper() == 250, "bulk did not update analog upper bound");

			// Negative case: edits targeting an emitter on another network must be rejected.
			check(helper, !menu.rename(PartTarget.of(rig.foreignEmitter), "Hijacked"),
					"foreign rename should fail");
			check(helper, !menu.setThreshold(PartTarget.of(rig.foreignEmitter), 999, 0),
					"foreign threshold edit should fail");
			check(helper, !rig.foreignEmitter.hasCustomInventoryName(), "foreign name was altered");
			check(helper, rig.foreignEmitter.getReportingValue() == 0, "foreign threshold was altered");

			helper.succeed();
		});
	}

	/** One bulk number for an item and a fluid emitter: 16 is 16 items for one and 16 buckets for the other. */
	static void bulkCountsFluidsInBuckets(GameTestHelper helper) {
		Rig rig = buildRig(helper);
		helper.runAfterDelay(BOOT_TICKS, () -> {
			activeGrid(helper, rig.terminal);
			var water = new GenericStack(AEFluidKey.of(Fluids.WATER), 1);
			rig.storage.getConfig().setStack(0, new GenericStack(AEItemKey.of(Items.IRON_INGOT), 1));
			rig.analog.getConfig().setStack(0, water);
			var menu = new EmitterTerminalMenu(TerminalContent.emitterMenu.get(), 1,
					TestCompat.player(helper, GameType.SURVIVAL).getInventory(), rig.terminal);
			var both = List.of(PartTarget.of(rig.storage), PartTarget.of(rig.analog));
			menu.bulkSetThreshold(both, 16);
			check(helper, rig.storage.getReportingValue() == 16, "items: " + rig.storage.getReportingValue());
			check(helper, rig.analog.upper() == 16_000 * MB, "millibuckets: " + rig.analog.upper());
			rig.storage.getConfig().setStack(0, water);
			menu.bulkSetThreshold(both, Long.MAX_VALUE);
			check(helper, rig.storage.getReportingValue() == Long.MAX_VALUE && rig.analog.upper() == Long.MAX_VALUE,
					"a huge number of buckets wrapped around: " + rig.storage.getReportingValue());
			helper.succeed();
		});
	}

	/** Numbers no screen sends: a negative one is 0 in every unit, and "keep" changes nothing on one bound. */
	static void oddBounds(GameTestHelper helper) {
		Rig rig = buildRig(helper);
		helper.runAfterDelay(BOOT_TICKS, () -> {
			activeGrid(helper, rig.terminal);
			rig.analog.getConfig().setStack(0, new GenericStack(AEFluidKey.of(Fluids.WATER), 1));
			var menu = new EmitterTerminalMenu(TerminalContent.emitterMenu.get(), 1,
					TestCompat.player(helper, GameType.SURVIVAL).getInventory(), rig.terminal);
			menu.bulkSetThreshold(List.of(PartTarget.of(rig.analog)), -5);
			check(helper, rig.analog.upper() == 0, "-5 buckets became " + rig.analog.upper());

			// The screen edits the upper bound of an analog emitter that was swapped for AE2's a moment ago.
			rig.storage.setReportingValue(50);
			menu.setThreshold(PartTarget.of(rig.storage), EmitterEditPayload.KEEP, 500);
			check(helper, rig.storage.getReportingValue() == 50, "kept as " + rig.storage.getReportingValue());
			helper.succeed();
		});
	}

	/** Emitters without a name stand by item, each item from the lowest threshold up, whatever their place. */
	static void sortsByItemAndThreshold(GameTestHelper helper) {
		EmitterEntry iron2 = row(0, Items.IRON_INGOT, 2000);
		EmitterEntry coal = row(1, Items.COAL, 9000);
		EmitterEntry iron1 = row(2, Items.IRON_INGOT, 1000);
		var sorted = EmitterEntry.sorted(List.of(iron2, coal, iron1));
		check(helper, sorted.equals(List.of(coal, iron1, iron2)), "wrong order: " + sorted);
		helper.succeed();
	}

	private static EmitterEntry row(int x, Item watched, long threshold) {
		return new EmitterEntry(new PartTarget(Level.OVERWORLD, new BlockPos(x, 64, 0), Direction.UP), EmitterKind.STORAGE,
				AEParts.LEVEL_EMITTER.asItem(), "", AEItemKey.of(watched), threshold, 0, 0, true);
	}

	private static Rig buildRig(GameTestHelper helper) {
		var level = helper.getLevel();
		// Network A
		helper.setBlock(new BlockPos(0, 1, 1), AEBlocks.CREATIVE_ENERGY_CELL.block());
		helper.setBlock(new BlockPos(1, 1, 1), AEBlocks.DRIVE.block());
		DriveBlockEntity.class.cast(TestCompat.at(helper, new BlockPos(1, 1, 1)))
				.getInternalInventory().setItemDirect(0, AEItems.ITEM_CELL_64K.stack());

		BlockPos cableA1 = helper.absolutePos(new BlockPos(2, 1, 1));
		BlockPos cableA2 = helper.absolutePos(new BlockPos(3, 1, 1));
		PartHelper.setPart(level, cableA1, null, null, AEParts.GLASS_CABLE.item(AEColor.TRANSPARENT));
		PartHelper.setPart(level, cableA2, null, null, AEParts.GLASS_CABLE.item(AEColor.TRANSPARENT));

		EmitterTerminalPart terminal = PartHelper.setPart(level, cableA1, Direction.NORTH, null,
				TerminalContent.emitterTerminal.get());
		StorageLevelEmitterPart storage = PartHelper.setPart(level, cableA1, Direction.SOUTH, null,
				AEParts.LEVEL_EMITTER.asItem());
		EnergyLevelEmitterPart energy = PartHelper.setPart(level, cableA2, Direction.NORTH, null,
				AEParts.ENERGY_LEVEL_EMITTER.asItem());
		@SuppressWarnings("unchecked")
		var analogItem = (IPartItem<AnalogLevelEmitterPart>) EmitterContent.item.get();
		AnalogLevelEmitterPart analog = PartHelper.setPart(level, cableA2, Direction.SOUTH, null, analogItem);

		// Separate Network B (not connected to A)
		helper.setBlock(new BlockPos(0, 1, 5), AEBlocks.CREATIVE_ENERGY_CELL.block());
		BlockPos cableB = helper.absolutePos(new BlockPos(1, 1, 5));
		PartHelper.setPart(level, cableB, null, null, AEParts.GLASS_CABLE.item(AEColor.TRANSPARENT));
		StorageLevelEmitterPart foreign = PartHelper.setPart(level, cableB, Direction.NORTH, null,
				AEParts.LEVEL_EMITTER.asItem());

		check(helper, terminal != null && storage != null && energy != null && analog != null && foreign != null,
				"failed to place all test parts");
		return new Rig(terminal, storage, energy, analog, foreign);
	}

	private static IGrid activeGrid(GameTestHelper helper, EmitterTerminalPart terminal) {
		var node = terminal.getGridNode();
		check(helper, node != null && node.isActive() && node.getGrid() != null, "emitter terminal is not online");
		return node.getGrid();
	}

	private static void check(GameTestHelper helper, boolean condition, String message) {
		TestCompat.check(condition, message);
	}

	private record Rig(
			EmitterTerminalPart terminal,
			StorageLevelEmitterPart storage,
			EnergyLevelEmitterPart energy,
			AnalogLevelEmitterPart analog,
			StorageLevelEmitterPart foreignEmitter) {
	}
}
