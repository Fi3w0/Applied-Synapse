package com.fiw.synapse.gametest;

import static com.fiw.synapse.gametest.AutomationNetwork.check;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import appeng.api.parts.IPartItem;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.GenericStack;
import appeng.blockentity.storage.DriveBlockEntity;
import appeng.parts.automation.IOBusPart;

/** The Network Scanner and Advanced AE's buses that import and export. */
final class AdvancedAeBusTests {
	static void importExportBusRefused(GameTestHelper helper) {
		ScannerImportBusTests.refusedThenDelivered(helper, BusNetwork.build(helper, part("import_export_bus_part")));
	}

	static void advancedBusRefused(GameTestHelper helper) {
		ScannerImportBusTests.refusedThenDelivered(helper, BusNetwork.build(helper, part("advanced_io_bus_part")));
	}

	/** What is on the filter is there to stay; anything else is imported. */
	static void filteredItemsStay(GameTestHelper helper) {
		IOBusPart bus = fullNetwork(helper, part("import_export_bus_part"));
		bus.getConfig().addFilter(AEItemKey.of(Items.IRON_INGOT));
		helper.startSequence()
				.thenIdle(BusNetwork.BOOT_TICKS)
				.thenExecuteFor(ScannerImportBusTests.STUCK_TICKS * 2, () -> check(helper,
						ScannerImportBusTests.stuck(helper, bus) == null, "reported for an item it only exports"))
				.thenExecute(() -> bus.getConfig().setStack(0, new GenericStack(AEItemKey.of(Items.GOLD_INGOT), 1)))
				.thenWaitUntil(() -> check(helper, ScannerImportBusTests.stuck(helper, bus) != null,
						"not reported for an item that is not on the filter"))
				.thenSucceed();
	}

	/** Three ingots with three to keep are fine; with two to keep, one has nowhere to go. */
	static void surplusRefused(GameTestHelper helper) {
		IOBusPart bus = fullNetwork(helper, part("advanced_io_bus_part"));
		AEItemKey iron = AEItemKey.of(Items.IRON_INGOT);
		bus.getConfig().setStack(0, new GenericStack(iron, 3));
		helper.startSequence()
				.thenIdle(BusNetwork.BOOT_TICKS)
				.thenExecuteFor(ScannerImportBusTests.STUCK_TICKS * 2, () -> check(helper,
						ScannerImportBusTests.stuck(helper, bus) == null, "reported for the stock it keeps"))
				.thenExecute(() -> bus.getConfig().setStack(0, new GenericStack(iron, 2)))
				.thenWaitUntil(() -> check(helper, ScannerImportBusTests.stuck(helper, bus) != null,
						"the surplus is not reported"))
				.thenSucceed();
	}

	/** Three ingots in front of a bus whose network has no storage. */
	private static IOBusPart fullNetwork(GameTestHelper helper, IPartItem<? extends IOBusPart> part) {
		IOBusPart bus = BusNetwork.build(helper, part);
		DriveBlockEntity.class.cast(TestCompat.at(helper, new BlockPos(1, 1, 1)))
				.getInternalInventory().setItemDirect(0, ItemStack.EMPTY);
		BusNetwork.chest(helper).setItem(0, new ItemStack(Items.IRON_INGOT, 3));
		return bus;
	}

	private AdvancedAeBusTests() {
	}

	@SuppressWarnings("unchecked")
	private static IPartItem<? extends IOBusPart> part(String name) {
		return (IPartItem<? extends IOBusPart>) net.minecraft.core.registries.BuiltInRegistries.ITEM.get(
				new net.minecraft.resources.ResourceLocation("advanced_ae", name));
	}
}
