package com.fiw.synapse.gametest;

import static com.fiw.synapse.gametest.StockKeeperTests.check;

import com.fiw.synapse.bus.BusContent;
import com.fiw.synapse.bus.RuleExportBusPart;
import com.fiw.synapse.core.RuleBusSettings;
import com.fiw.synapse.core.filter.Rule;
import com.fiw.synapse.core.filter.RuleKind;

import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.Items;

import appeng.api.stacks.AEItemKey;
import appeng.core.definitions.AEItems;

/** The ME Rule Export Bus on a real network. */
final class RuleExportBusTests {
	/** Allow #forge:ingots but deny gold: iron leaves the network, gold and dirt stay. */
	static void exportsWhatTheRulesAllow(GameTestHelper helper) {
		RuleExportBusPart bus = BusNetwork.build(helper, BusContent.exportBus.get());
		helper.startSequence()
				.thenIdle(BusNetwork.BOOT_TICKS)
				.thenExecute(() -> {
					BusNetwork.insert(helper, bus, AEItemKey.of(Items.IRON_INGOT), 100);
					BusNetwork.insert(helper, bus, AEItemKey.of(Items.GOLD_INGOT), 50);
					BusNetwork.insert(helper, bus, AEItemKey.of(Items.DIRT), 50);
					check(helper, bus.getUpgrades().addItems(BusNetwork.filterCard(false,
							Rule.of(RuleKind.ITEM, "minecraft:gold_ingot", false),
							Rule.of(RuleKind.TAG, "#" + Loader.TAGS + ":ingots", true))).isEmpty(), "the filter did not fit");
					check(helper, bus.getUpgrades().addItems(AEItems.SPEED_CARD.stack()).isEmpty(),
							"the speed card did not fit");
				})
				.thenWaitUntil(() -> check(helper, BusNetwork.inChest(helper, Items.IRON_INGOT) == 100,
						"iron in chest " + BusNetwork.inChest(helper, Items.IRON_INGOT)))
				.thenExecute(() -> {
					check(helper, BusNetwork.inChest(helper, Items.GOLD_INGOT) == 0, "gold was exported");
					check(helper, BusNetwork.inChest(helper, Items.DIRT) == 0, "dirt was exported");
					check(helper, BusNetwork.stored(helper, bus, AEItemKey.of(Items.IRON_INGOT)) == 0, "iron left");
					check(helper, BusNetwork.stored(helper, bus, AEItemKey.of(Items.GOLD_INGOT)) == 50, "gold lost");
				})
				.thenSucceed();
	}

	/** Negative: without a Rule Filter the bus moves nothing, even with an inverted filter missing. */
	static void withoutFilterNothingMoves(GameTestHelper helper) {
		RuleExportBusPart bus = BusNetwork.build(helper, BusContent.exportBus.get());
		helper.startSequence()
				.thenIdle(BusNetwork.BOOT_TICKS)
				.thenExecute(() -> {
					BusNetwork.insert(helper, bus, AEItemKey.of(Items.IRON_INGOT), 64);
					bus.getUpgrades().addItems(AEItems.SPEED_CARD.stack());
				})
				.thenIdle(100)
				.thenExecute(() -> {
					check(helper, BusNetwork.chest(helper).isEmpty(), "something was exported");
					check(helper, BusNetwork.stored(helper, bus, AEItemKey.of(Items.IRON_INGOT)) == 64, "iron lost");
				})
				.thenSucceed();
	}

	/** With a scan limit of 1 the bus still reaches every allowed type, one per operation. */
	static void scanLimitRotates(GameTestHelper helper) {
		RuleExportBusPart bus = BusNetwork.build(helper, BusContent.exportBus.get());
		var normal = BusContent.settings;
		helper.startSequence()
				.thenIdle(BusNetwork.BOOT_TICKS)
				.thenExecute(() -> {
					for (var item : new net.minecraft.world.item.Item[] { Items.IRON_INGOT, Items.GOLD_INGOT,
							Items.COPPER_INGOT, Items.DIRT, Items.STONE }) {
						BusNetwork.insert(helper, bus, AEItemKey.of(item), 5);
					}
					var base = normal.get();
					BusContent.settings = () -> new RuleBusSettings(base.operationsMultiplier(), 1,
							base.energyPerItem(), base.regulatorDefault());
					bus.getUpgrades().addItems(BusNetwork.filterCard(false, Rule.of(RuleKind.TAG, "#" + Loader.TAGS + ":ingots", true)));
				})
				.thenWaitUntil(() -> check(helper, BusNetwork.inChest(helper, Items.IRON_INGOT) == 5
						&& BusNetwork.inChest(helper, Items.GOLD_INGOT) == 5
						&& BusNetwork.inChest(helper, Items.COPPER_INGOT) == 5, "not every ingot type was reached"))
				.thenExecute(() -> {
					BusContent.settings = normal;
					check(helper, BusNetwork.inChest(helper, Items.DIRT) == 0, "dirt was exported");
				})
				.thenSucceed();
	}

	private RuleExportBusTests() {
	}
}
