package com.fiw.synapse.neoforge.gametest;

import static com.fiw.synapse.neoforge.gametest.StockKeeperTests.check;

import com.fiw.synapse.bus.BusContent;
import com.fiw.synapse.core.scanner.ProblemKind;
import com.fiw.synapse.core.scanner.ScannerSettings;
import com.fiw.synapse.grid.GridLink;
import com.fiw.synapse.scanner.Problem;
import com.fiw.synapse.scanner.ProblemCollector;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import appeng.api.config.RedstoneMode;
import appeng.api.config.Settings;
import appeng.api.stacks.AEItemKey;
import appeng.blockentity.storage.DriveBlockEntity;
import appeng.core.definitions.AEItems;
import appeng.core.definitions.AEParts;
import appeng.parts.AEBasePart;
import appeng.parts.automation.ImportBusPart;

/** The Network Scanner's stuck import buses: something waits, and the network takes none of it. */
final class ScannerImportBusTests {
	static final int STUCK_TICKS = 40;
	private static final ScannerSettings SETTINGS = new ScannerSettings(ScannerSettings.DEFAULT_SCAN_TICKS,
			ScannerSettings.DEFAULT_RANGE, ScannerSettings.DEFAULT_MAX_OUTLINES, STUCK_TICKS / 20,
			ScannerSettings.DEFAULT_ENERGY_PER_SCAN, ScannerSettings.DEFAULT_CAPACITY,
			ScannerSettings.DEFAULT_MEMORY_LIMIT, true);

	private ScannerImportBusTests() {
	}

	/** AE2's own import bus in front of a network with no storage left. */
	static void ae2ImportBusRefused(GameTestHelper helper) {
		refusedThenDelivered(helper, BusNetwork.build(helper, AEParts.IMPORT_BUS.get()));
	}

	/** The Rule Import Bus does not hold anything back in this case, so it needs the same check. */
	static void ruleImportBusRefused(GameTestHelper helper) {
		var bus = BusNetwork.build(helper, BusContent.importBus.get());
		bus.getUpgrades().addItems(BusNetwork.filterCard(true));
		refusedThenDelivered(helper, bus);
	}

	static void refusedThenDelivered(GameTestHelper helper, AEBasePart bus) {
		var drive = DriveBlockEntity.class.cast(helper.getBlockEntity(new BlockPos(1, 1, 1)))
				.getInternalInventory();
		ItemStack cell = drive.getStackInSlot(0).copy();
		drive.setItemDirect(0, ItemStack.EMPTY);
		BusNetwork.chest(helper).setItem(0, new ItemStack(Items.IRON_INGOT, 3));
		helper.startSequence()
				.thenIdle(BusNetwork.BOOT_TICKS)
				.thenExecute(() -> check(helper, stuck(helper, bus) == null, "stuck before the stuck time"))
				.thenWaitUntil(() -> {
					Problem problem = stuck(helper, bus);
					check(helper, problem != null, "import bus with a refusing network not reported");
					check(helper, problem.detail().getString().contains("Iron Ingot"),
							"the report does not name what waits: " + problem.detail().getString());
				})
				.thenExecute(() -> drive.setItemDirect(0, cell))
				.thenWaitUntil(() -> check(helper,
						BusNetwork.inChest(helper, Items.IRON_INGOT) == 0 && stuck(helper, bus) == null,
						"still reported after the network got room"))
				.thenSucceed();
	}

	/** What the bus would not take anyway, or may not take now, does not make it stuck. */
	static void importBusWithNothingToDo(GameTestHelper helper) {
		ImportBusPart bus = BusNetwork.build(helper, AEParts.IMPORT_BUS.get());
		DriveBlockEntity.class.cast(helper.getBlockEntity(new BlockPos(1, 1, 1)))
				.getInternalInventory().setItemDirect(0, ItemStack.EMPTY);
		BusNetwork.chest(helper).setItem(0, new ItemStack(Items.IRON_INGOT, 3));
		bus.getConfig().addFilter(AEItemKey.of(Items.GOLD_INGOT));
		helper.startSequence()
				.thenIdle(BusNetwork.BOOT_TICKS)
				.thenExecuteFor(STUCK_TICKS * 2, () -> check(helper, stuck(helper, bus) == null,
						"reported for an item outside its filter"))
				.thenExecute(() -> {
					bus.getConfig().clear();
					bus.getUpgrades().addItems(AEItems.REDSTONE_CARD.stack());
					bus.getConfigManager().putSetting(Settings.REDSTONE_CONTROLLED, RedstoneMode.HIGH_SIGNAL);
				})
				.thenExecuteFor(STUCK_TICKS * 2, () -> check(helper, stuck(helper, bus) == null,
						"reported while paused by redstone"))
				.thenExecute(() -> bus.getConfigManager().putSetting(Settings.REDSTONE_CONTROLLED,
						RedstoneMode.LOW_SIGNAL))
				.thenWaitUntil(() -> check(helper, stuck(helper, bus) != null,
						"not reported once redstone lets it work"))
				.thenSucceed();
	}

	static Problem stuck(GameTestHelper helper, AEBasePart bus) {
		GridLink link = new GridLink(helper.getLevel().dimension(), helper.absolutePos(BusNetwork.BUS));
		return ProblemCollector.scan(helper.getLevel().getServer(), link, BusNetwork.grid(helper, bus), SETTINGS)
				.problems().stream().filter(p -> p.box().kind() == ProblemKind.BUS_STUCK).findFirst().orElse(null);
	}
}
