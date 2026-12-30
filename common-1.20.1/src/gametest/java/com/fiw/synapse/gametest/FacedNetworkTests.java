package com.fiw.synapse.gametest;

import static com.fiw.synapse.gametest.StockKeeperTests.check;

import com.fiw.synapse.bus.BusContent;
import com.fiw.synapse.bus.RuleStorageBusPart;
import com.fiw.synapse.core.filter.Rule;
import com.fiw.synapse.core.filter.RuleKind;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;

import appeng.api.config.Actionable;
import appeng.api.networking.security.IActionSource;
import appeng.api.networking.ticking.TickRateModulation;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.GenericStack;
import appeng.api.storage.MEStorage;
import appeng.blockentity.misc.InterfaceBlockEntity;
import appeng.blockentity.storage.DriveBlockEntity;
import appeng.core.definitions.AEBlocks;
import appeng.core.definitions.AEItems;

/** The Rule Storage Bus on targets that AE2's own storage bus handles through block capabilities. */
final class FacedNetworkTests {
	private static final AEItemKey IRON = AEItemKey.of(Items.IRON_INGOT);
	private static final AEItemKey GOLD = AEItemKey.of(Items.GOLD_INGOT);

	/**
	 * A bus on an ME Interface shows the interface's whole network, as AE2's storage bus does:
	 * it lists, inserts by the rules, and the Regulator Card counts what that network holds. Once
	 * the interface stocks something, it offers only its own slots.
	 */
	static void linksToAnInterfacesNetwork(GameTestHelper helper) {
		RuleStorageBusPart bus = BusNetwork.build(helper, BusContent.storageBus.get());
		helper.setBlock(BusNetwork.CHEST, AEBlocks.INTERFACE.block());
		BlockPos drive = BusNetwork.CHEST.east();
		helper.setBlock(drive, AEBlocks.DRIVE.block());
		DriveBlockEntity.class.cast(TestCompat.at(helper, drive)).getInternalInventory()
				.setItemDirect(0, AEItems.ITEM_CELL_64K.stack());
		helper.setBlock(drive.east(), AEBlocks.CREATIVE_ENERGY_CELL.block());
		helper.startSequence()
				.thenIdle(BusNetwork.BOOT_TICKS)
				.thenExecute(() -> {
					bus.getUpgrades().addItems(BusNetwork.filterCard(false, Rule.of(RuleKind.TAG, "#" + Loader.TAGS + ":ingots", true)));
					bus.getUpgrades().addItems(RegulatorTests.regulator(12));
					bus.setPriority(1);
					check(helper, far(helper).insert(IRON, 5, Actionable.MODULATE, IActionSource.empty()) == 5,
							"the far network took no iron");
				})
				.thenWaitUntil(() -> check(helper, BusNetwork.stored(helper, bus, IRON) == 5,
						"the far network's iron is not listed: " + BusNetwork.stored(helper, bus, IRON)))
				.thenExecute(() -> {
					BusNetwork.insert(helper, bus, IRON, 64);
					long there = far(helper).getAvailableStacks().get(IRON);
					check(helper, there == 12, "the far network holds " + there + " iron, not the 12 it is regulated to");
					BusNetwork.insert(helper, bus, AEItemKey.of(Items.DIRT), 3);
					check(helper, far(helper).getAvailableStacks().get(AEItemKey.of(Items.DIRT)) == 0,
							"dirt went through the filter");
					check(helper, BusNetwork.stored(helper, bus, IRON) == 69,
							"iron in all: " + BusNetwork.stored(helper, bus, IRON));
					far(helper).insert(GOLD, 1, Actionable.MODULATE, IActionSource.empty());
					InterfaceBlockEntity.class.cast(TestCompat.at(helper, BusNetwork.CHEST)).getInterfaceLogic()
							.getConfig().setStack(0, new GenericStack(GOLD, 1));
				})
				.thenWaitUntil(() -> check(helper, BusNetwork.stored(helper, bus, IRON) == 57
						&& BusNetwork.stored(helper, bus, GOLD) == 1,
						"a stocking interface still shows its network: iron " + BusNetwork.stored(helper, bus, IRON)))
				.thenSucceed();
	}

	/** A block that gains, swaps and loses its inventory without changing in any other way. */
	static void noticesChangedCapabilities(GameTestHelper helper) {
		RuleStorageBusPart bus = BusNetwork.build(helper, BusContent.storageBus.get());
		helper.setBlock(BusNetwork.CHEST, Blocks.LECTERN);
		helper.startSequence()
				.thenIdle(BusNetwork.BOOT_TICKS)
				.thenExecute(() -> {
					bus.getUpgrades().addItems(BusNetwork.filterCard(false, Rule.of(RuleKind.TAG, "#" + Loader.TAGS + ":ingots", true)));
					SwitchableInventory.offer(helper, BusNetwork.CHEST, 5);
				})
				.thenWaitUntil(() -> check(helper, BusNetwork.stored(helper, bus, GOLD) == 5,
						"the new inventory is not listed: " + BusNetwork.stored(helper, bus, GOLD)))
				.thenExecute(() -> SwitchableInventory.offer(helper, BusNetwork.CHEST, 9))
				.thenWaitUntil(() -> check(helper, BusNetwork.stored(helper, bus, GOLD) == 9,
						"the swapped inventory is not listed: " + BusNetwork.stored(helper, bus, GOLD)))
				.thenExecute(() -> SwitchableInventory.offer(helper, BusNetwork.CHEST, 0))
				.thenExecute(() -> {
					long taken = BusNetwork.grid(helper, bus).getStorageService().getInventory().extract(GOLD, 9,
							Actionable.MODULATE, IActionSource.empty());
					check(helper, taken == 0, "took " + taken + " gold out of an inventory that is gone");
				})
				.thenSucceed();
	}

	/** An inventory that appears right after the bus is placed, before its first tick, is found too. */
	static void noticesCapabilitiesBeforeFirstTick(GameTestHelper helper) {
		RuleStorageBusPart bus = BusNetwork.build(helper, BusContent.storageBus.get());
		helper.setBlock(BusNetwork.CHEST, Blocks.LECTERN);
		SwitchableInventory.offer(helper, BusNetwork.CHEST, 5);
		helper.startSequence()
				.thenIdle(BusNetwork.BOOT_TICKS)
				.thenExecute(() -> bus.getUpgrades()
						.addItems(BusNetwork.filterCard(false, Rule.of(RuleKind.TAG, "#" + Loader.TAGS + ":ingots", true))))
				.thenWaitUntil(() -> check(helper, BusNetwork.stored(helper, bus, GOLD) == 5,
						"the inventory is not listed: " + BusNetwork.stored(helper, bus, GOLD)))
				.thenSucceed();
	}

	/**
	 * A bus with nothing to watch sleeps, as AE2's storage bus does: on a network, which tells about
	 * its own changes, and on a block without an inventory. It still wakes for a new target.
	 */
	static void sleepsWithNothingToWatch(GameTestHelper helper) {
		RuleStorageBusPart bus = BusNetwork.build(helper, BusContent.storageBus.get());
		helper.setBlock(BusNetwork.CHEST, AEBlocks.INTERFACE.block());
		helper.setBlock(BusNetwork.CHEST.east(), AEBlocks.CREATIVE_ENERGY_CELL.block());
		helper.startSequence()
				.thenIdle(BusNetwork.BOOT_TICKS)
				.thenExecute(() -> bus.getUpgrades()
						.addItems(BusNetwork.filterCard(false, Rule.of(RuleKind.TAG, "#" + Loader.TAGS + ":ingots", true))))
				.thenWaitUntil(() -> check(helper, bus.hasTarget(), "the interface's network was not found"))
				.thenExecute(() -> {
					checkSleeps(helper, bus, "an interface");
					helper.setBlock(BusNetwork.CHEST, Blocks.LECTERN);
				})
				.thenWaitUntil(() -> check(helper, !bus.hasTarget(), "the removed interface is still a target"))
				.thenExecute(() -> {
					checkSleeps(helper, bus, "a plain block");
					SwitchableInventory.offer(helper, BusNetwork.CHEST, 5);
				})
				.thenWaitUntil(() -> check(helper, BusNetwork.stored(helper, bus, GOLD) == 5,
						"the sleeping bus missed the new inventory"))
				.thenSucceed();
	}

	private static void checkSleeps(GameTestHelper helper, RuleStorageBusPart bus, String target) {
		TickRateModulation next = bus.tickingRequest(bus.getMainNode().getNode(), 20);
		check(helper, next == TickRateModulation.SLEEP, "the bus on " + target + " wants " + next);
	}

	private static MEStorage far(GameTestHelper helper) {
		var grid = InterfaceBlockEntity.class.cast(TestCompat.at(helper, BusNetwork.CHEST)).getMainNode().getGrid();
		check(helper, grid != null, "the interface has no network");
		return grid.getStorageService().getInventory();
	}

	private FacedNetworkTests() {
	}
}
