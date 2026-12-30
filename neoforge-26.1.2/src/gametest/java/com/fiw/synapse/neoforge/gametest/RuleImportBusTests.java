package com.fiw.synapse.neoforge.gametest;

import static com.fiw.synapse.neoforge.gametest.StockKeeperTests.check;

import com.fiw.synapse.bus.BusContent;
import com.fiw.synapse.bus.RuleImportBusPart;
import com.fiw.synapse.core.filter.Rule;
import com.fiw.synapse.core.filter.RuleKind;

import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import appeng.api.stacks.AEItemKey;

/** The ME Rule Import Bus on a real network. */
final class RuleImportBusTests {
	/** Allow damaged items only: the damaged sword is imported from slot 5, the new one stays. */
	static void importsWhatTheRulesAllow(GameTestHelper helper) {
		RuleImportBusPart bus = BusNetwork.build(helper, BusContent.importBus.get());
		ItemStack damaged = new ItemStack(Items.IRON_SWORD);
		damaged.setDamageValue(20);
		helper.startSequence()
				.thenIdle(BusNetwork.BOOT_TICKS)
				.thenExecute(() -> {
					BusNetwork.chest(helper).setItem(0, new ItemStack(Items.IRON_SWORD));
					BusNetwork.chest(helper).setItem(5, damaged.copy());
					BusNetwork.chest(helper).setItem(9, new ItemStack(Items.IRON_INGOT, 40));
					bus.getUpgrades().addItems(BusNetwork.filterCard(false, Rule.of(RuleKind.DAMAGED, "", true)));
				})
				.thenWaitUntil(() -> check(helper, BusNetwork.stored(helper, bus, AEItemKey.of(damaged)) == 1,
						"the damaged sword was not imported"))
				.thenIdle(20)
				.thenExecute(() -> {
					check(helper, BusNetwork.inChest(helper, Items.IRON_SWORD) == 1, "the new sword was imported");
					check(helper, BusNetwork.inChest(helper, Items.IRON_INGOT) == 40, "ingots were imported");
				})
				.thenSucceed();
	}

	/** Negative and invert: deny dirt with "else allow" on; everything but dirt comes in. */
	static void invertImportsTheRestButNotTheDenied(GameTestHelper helper) {
		RuleImportBusPart bus = BusNetwork.build(helper, BusContent.importBus.get());
		helper.startSequence()
				.thenIdle(BusNetwork.BOOT_TICKS)
				.thenExecute(() -> {
					BusNetwork.chest(helper).setItem(0, new ItemStack(Items.DIRT, 30));
					BusNetwork.chest(helper).setItem(1, new ItemStack(Items.COBBLESTONE, 30));
					bus.getUpgrades().addItems(BusNetwork.filterCard(true,
							Rule.of(RuleKind.ITEM, "minecraft:dirt", false)));
				})
				.thenWaitUntil(() -> check(helper,
						BusNetwork.stored(helper, bus, AEItemKey.of(Items.COBBLESTONE)) == 30, "cobblestone not in"))
				.thenIdle(20)
				.thenExecute(() -> {
					check(helper, BusNetwork.inChest(helper, Items.DIRT) == 30, "dirt was imported");
					check(helper, BusNetwork.stored(helper, bus, AEItemKey.of(Items.DIRT)) == 0, "dirt in network");
				})
				.thenSucceed();
	}

	private RuleImportBusTests() {
	}
}
