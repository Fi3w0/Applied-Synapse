package com.fiw.synapse.neoforge.gametest;

import static com.fiw.synapse.neoforge.gametest.StockKeeperTests.check;

import java.util.List;

import com.fiw.synapse.bus.BusContent;
import com.fiw.synapse.bus.Refusals;
import com.fiw.synapse.bus.RuleExportBusPart;
import com.fiw.synapse.bus.RuleIOBusPart;
import com.fiw.synapse.bus.RuleImportBusPart;
import com.fiw.synapse.bus.RuleStorageBusPart;
import com.fiw.synapse.core.filter.Rule;
import com.fiw.synapse.core.filter.RuleKind;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.world.Container;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.KeyCounter;
import appeng.api.storage.MEStorage;

/** A device costs the same after many kinds of items went past it as on its first day. */
final class LongRunTests {
	private static final int KINDS = 1000;

	/** A chest that many kinds of items pass through is listed as cheaply as a new one. */
	static void storageBusForgetsWhatLeft(GameTestHelper helper) {
		RuleStorageBusPart bus = BusNetwork.build(helper, BusContent.storageBus.get());
		bus.getUpgrades().addItems(BusNetwork.filterCard(true));
		MEStorage[] view = new MEStorage[1];
		helper.startSequence()
				.thenIdle(BusNetwork.BOOT_TICKS)
				.thenWaitUntil(() -> {
					bus.mountInventories((storage, priority) -> view[0] = storage);
					check(helper, view[0] != null, "the bus did not find the chest");
				})
				.thenExecute(() -> compare(helper, () -> {
					bus.tickingRequest(bus.getGridNode(), 5);
					view[0].getAvailableStacks(new KeyCounter());
				}))
				.thenSucceed();
	}

	static void importBusForgetsWhatLeft(GameTestHelper helper) {
		RuleImportBusPart bus = BusNetwork.build(helper, BusContent.importBus.get());
		bus.getUpgrades().addItems(BusNetwork.filterCard(false, Rule.of(RuleKind.ITEM, "minecraft:barrier", true)));
		looksForgetWhatLeft(helper, bus);
	}

	/** What a chest held when it refused something is compared on each operation of an export bus. */
	static void exportBusForgetsWhatLeft(GameTestHelper helper) {
		RuleExportBusPart bus = BusNetwork.build(helper, BusContent.exportBus.get());
		Refusals refusals = new Refusals();
		helper.startSequence()
				.thenIdle(BusNetwork.BOOT_TICKS)
				.thenExecute(() -> {
					BusNetwork.grid(helper, bus);
					List<MEStorage> chest = List.of(new ContainerStorage(BusNetwork.chest(helper)));
					compare(helper, () -> {
						refusals.begin(chest, 1, true);
						refusals.add(AEItemKey.of(Items.BARRIER), chest);
						refusals.begin(chest, 1, true);
					});
				})
				.thenSucceed();
	}

	/** Lists a chest as it is, for what is not about finding the chest. */
	private record ContainerStorage(Container chest) implements MEStorage {
		@Override
		public void getAvailableStacks(KeyCounter out) {
			for (int slot = 0; slot < chest.getContainerSize(); slot++) {
				ItemStack stack = chest.getItem(slot);
				if (!stack.isEmpty()) {
					out.add(AEItemKey.of(stack), stack.getCount());
				}
			}
		}

		@Override
		public Component getDescription() {
			return Component.empty();
		}
	}

	private static void looksForgetWhatLeft(GameTestHelper helper, RuleIOBusPart bus) {
		helper.startSequence()
				.thenIdle(BusNetwork.BOOT_TICKS)
				.thenExecute(() -> {
					BusNetwork.grid(helper, bus);
					compare(helper, () -> bus.tickingRequest(bus.getGridNode(), 5));
				})
				.thenSucceed();
	}

	/** Time of one look at a chest with one item in it, before and after many other kinds were in there. */
	private static void compare(GameTestHelper helper, Runnable look) {
		Container chest = BusNetwork.chest(helper);
		chest.setItem(0, new ItemStack(Items.COBBLESTONE));
		long before = PerfMeter.fastest(look);
		passThrough(chest, look);
		chest.setItem(0, new ItemStack(Items.COBBLESTONE));
		long after = PerfMeter.fastest(look);
		check(helper, after < 3 * before + 1000, "a look takes " + after + " ns after " + KINDS
				+ " kinds of items, " + before + " before");
	}

	/** Puts many kinds of items into the chest, a chest full at a time, looks at each lot, and leaves the chest empty. */
	static void passThrough(Container chest, Runnable look) {
		int size = chest.getContainerSize();
		for (int from = 1; from <= KINDS; from += size) {
			for (int slot = 0; slot < size; slot++) {
				Item item = BuiltInRegistries.ITEM.byId(from + slot);
				chest.setItem(slot, new ItemStack(item));
			}
			look.run();
		}
		chest.clearContent();
	}

	/** Report rows: the same looks after many kinds of items went through the chest. */
	static void report(PerfBase base, PerfMeter meter, MEStorage ours) {
		var importBus = (RuleImportBusPart) base.importBus;
		var storageBus = (RuleStorageBusPart) base.storageBus;
		Runnable pull = () -> importBus.tickingRequest(importBus.getGridNode(), 5);
		Runnable list = () -> {
			storageBus.tickingRequest(storageBus.getGridNode(), 5);
			ours.getAvailableStacks();
		};
		base.refill(2, false);
		meter.measure("rule import bus, empty chest", pull);
		passThrough(base.chest(2), pull);
		meter.measure("rule import bus, empty chest, later", pull);
		base.refill(6, true);
		meter.measure("rule storage bus, look and list", list);
		passThrough(base.chest(6), list);
		base.refill(6, true);
		meter.measure("rule storage bus, look and list, later", list);
	}

	private LongRunTests() {
	}
}
