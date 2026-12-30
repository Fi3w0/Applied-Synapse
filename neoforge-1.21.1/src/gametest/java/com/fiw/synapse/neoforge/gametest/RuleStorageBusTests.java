package com.fiw.synapse.neoforge.gametest;

import static com.fiw.synapse.neoforge.gametest.StockKeeperTests.check;

import com.fiw.synapse.bus.BusContent;
import com.fiw.synapse.bus.RuleStorageBusPart;
import com.fiw.synapse.core.filter.Rule;
import com.fiw.synapse.core.filter.RuleKind;

import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import appeng.api.config.Actionable;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEItemKey;

/** The ME Rule Storage Bus on a real network, with a drive beside it. */
final class RuleStorageBusTests {
	/**
	 * The gear chest: allowed ingots land in the chest, dirt goes to the
	 * drive. A stick already in the chest is denied, so the network neither lists nor extracts it.
	 */
	static void partitionsTheChest(GameTestHelper helper) {
		RuleStorageBusPart bus = BusNetwork.build(helper, BusContent.storageBus.get());
		helper.startSequence()
				.thenIdle(BusNetwork.BOOT_TICKS)
				.thenExecute(() -> {
					BusNetwork.chest(helper).setItem(0, new ItemStack(Items.GOLD_INGOT, 3));
					BusNetwork.chest(helper).setItem(1, new ItemStack(Items.STICK, 7));
					bus.getUpgrades().addItems(BusNetwork.filterCard(false, Rule.of(RuleKind.TAG, "#c:ingots", true)));
					bus.setPriority(1);
				})
				.thenWaitUntil(() -> check(helper, BusNetwork.stored(helper, bus, AEItemKey.of(Items.GOLD_INGOT)) == 3,
						"the chest's gold is not listed"))
				.thenExecute(() -> {
					BusNetwork.insert(helper, bus, AEItemKey.of(Items.IRON_INGOT), 20);
					BusNetwork.insert(helper, bus, AEItemKey.of(Items.DIRT), 20);
					check(helper, BusNetwork.inChest(helper, Items.IRON_INGOT) == 20, "iron did not land in the chest");
					check(helper, BusNetwork.inChest(helper, Items.DIRT) == 0, "dirt landed in the chest");
					check(helper, BusNetwork.stored(helper, bus, AEItemKey.of(Items.STICK)) == 0, "the stick is listed");
					long taken = BusNetwork.grid(helper, bus).getStorageService().getInventory()
							.extract(AEItemKey.of(Items.STICK), 7, Actionable.MODULATE, IActionSource.empty());
					check(helper, taken == 0 && BusNetwork.inChest(helper, Items.STICK) == 7, "the stick was taken");
				})
				.thenSucceed();
	}

	/** Negative: without a Rule Filter the chest is not part of the network at all. */
	static void withoutFilterTheChestIsHidden(GameTestHelper helper) {
		RuleStorageBusPart bus = BusNetwork.build(helper, BusContent.storageBus.get());
		helper.startSequence()
				.thenIdle(BusNetwork.BOOT_TICKS)
				.thenExecute(() -> BusNetwork.chest(helper).setItem(0, new ItemStack(Items.GOLD_INGOT, 3)))
				.thenIdle(40)
				.thenExecute(() -> {
					BusNetwork.insert(helper, bus, AEItemKey.of(Items.IRON_INGOT), 5);
					check(helper, BusNetwork.stored(helper, bus, AEItemKey.of(Items.GOLD_INGOT)) == 0, "gold listed");
					check(helper, BusNetwork.inChest(helper, Items.IRON_INGOT) == 0, "iron landed in the chest");
				})
				.thenSucceed();
	}

	private RuleStorageBusTests() {
	}
}
