package com.fiw.synapse.gametest;

import static com.fiw.synapse.gametest.StockKeeperTests.check;

import com.fiw.synapse.bus.BusContent;
import com.fiw.synapse.bus.RuleExportBusPart;
import com.fiw.synapse.bus.RuleImportBusPart;
import com.fiw.synapse.bus.RuleStorageBusPart;
import com.fiw.synapse.card.CardContent;
import com.fiw.synapse.card.RegulatorCardItem;
import com.fiw.synapse.card.RegulatorMenu;
import com.fiw.synapse.core.RuleBusSettings;
import com.fiw.synapse.core.filter.Rule;
import com.fiw.synapse.core.filter.RuleKind;

import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;

import appeng.api.stacks.AEItemKey;
import appeng.api.upgrades.IUpgradeableObject;

/** The Regulator Card in each Rule bus, and its screen. N counts each item separately. */
final class RegulatorTests {
	private static final AEItemKey IRON = AEItemKey.of(Items.IRON_INGOT);

	static ItemStack regulator(int limit) {
		ItemStack card = new ItemStack(CardContent.regulator.get());
		RegulatorCardItem.setLimit(card, limit);
		return card;
	}

	private static void cards(IUpgradeableObject bus, int limit) {
		bus.getUpgrades().addItems(BusNetwork.filterCard(false, Rule.of(RuleKind.TAG, "#" + Loader.TAGS + ":ingots", true)));
		bus.getUpgrades().addItems(regulator(limit));
	}

	/** Import with N = 30 from 100 iron and 10 gold: 70 iron and no gold come in. */
	static void importLeavesN(GameTestHelper helper) {
		RuleImportBusPart bus = BusNetwork.build(helper, BusContent.importBus.get());
		helper.startSequence()
				.thenIdle(BusNetwork.BOOT_TICKS)
				.thenExecute(() -> {
					BusNetwork.chest(helper).setItem(0, new ItemStack(Items.IRON_INGOT, 64));
					BusNetwork.chest(helper).setItem(1, new ItemStack(Items.IRON_INGOT, 36));
					BusNetwork.chest(helper).setItem(2, new ItemStack(Items.GOLD_INGOT, 10));
					cards(bus, 30);
				})
				.thenWaitUntil(() -> check(helper, BusNetwork.stored(helper, bus, IRON) == 70,
						"iron in network " + BusNetwork.stored(helper, bus, IRON)))
				.thenIdle(20)
				.thenExecute(() -> {
					check(helper, BusNetwork.inChest(helper, Items.IRON_INGOT) == 30, "iron left in chest");
					check(helper, BusNetwork.inChest(helper, Items.GOLD_INGOT) == 10, "gold was imported");
				})
				.thenSucceed();
	}

	/** Export with N = 40: the chest stops at 40 iron; N = 0 (the negative case) sends nothing. */
	static void exportStopsAtN(GameTestHelper helper) {
		RuleExportBusPart bus = BusNetwork.build(helper, BusContent.exportBus.get());
		helper.startSequence()
				.thenIdle(BusNetwork.BOOT_TICKS)
				.thenExecute(() -> {
					BusNetwork.insert(helper, bus, IRON, 100);
					BusNetwork.chest(helper).setItem(0, new ItemStack(Items.IRON_INGOT, 10));
					cards(bus, 40);
				})
				.thenWaitUntil(() -> check(helper, BusNetwork.inChest(helper, Items.IRON_INGOT) == 40,
						"iron in chest " + BusNetwork.inChest(helper, Items.IRON_INGOT)))
				.thenIdle(20)
				.thenExecute(() -> {
					check(helper, BusNetwork.inChest(helper, Items.IRON_INGOT) == 40, "went past N");
					check(helper, BusNetwork.stored(helper, bus, IRON) == 70, "network iron wrong");
					BusNetwork.chest(helper).clearContent();
					RegulatorCardItem.setLimit(bus.getUpgrades().getStackInSlot(1), 0);
					bus.upgradesChanged();
				})
				.thenIdle(40)
				.thenExecute(() -> check(helper, BusNetwork.chest(helper).isEmpty(), "N = 0 still exported"))
				.thenSucceed();
	}

	/** Storage with N = 16 above the drive: 50 iron in gives 16 in the chest and 34 on the drive. */
	static void storageFillsToN(GameTestHelper helper) {
		RuleStorageBusPart bus = BusNetwork.build(helper, BusContent.storageBus.get());
		helper.startSequence()
				.thenIdle(BusNetwork.BOOT_TICKS)
				.thenExecute(() -> {
					cards(bus, 16);
					bus.setPriority(1);
				})
				.thenIdle(10)
				.thenExecute(() -> {
					BusNetwork.insert(helper, bus, IRON, 50);
					check(helper, BusNetwork.inChest(helper, Items.IRON_INGOT) == 16,
							"iron in chest " + BusNetwork.inChest(helper, Items.IRON_INGOT));
					check(helper, BusNetwork.stored(helper, bus, IRON) == 50, "iron lost");
				})
				.thenSucceed();
	}

	/** The screen sets N on the held card, clamped; an unset card reads the server default. */
	static void menuSetsN(GameTestHelper helper) {
		Player player = TestCompat.player(helper, GameType.SURVIVAL);
		player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(CardContent.regulator.get()));
		var menu = new RegulatorMenu(1, player.getInventory());
		check(helper, menu.limit() == RuleBusSettings.DEFAULT.regulatorDefault(), "default " + menu.limit());
		menu.apply(250);
		check(helper, RegulatorCardItem.limit(player.getMainHandItem()) == 250, "N was not stored");
		menu.apply(-5);
		check(helper, menu.limit() == 0, "a negative N was kept: " + menu.limit());
		menu.apply(Integer.MAX_VALUE);
		check(helper, menu.limit() == RegulatorCardItem.MAX_LIMIT, "N above the cap was kept");
		helper.succeed();
	}

	private RegulatorTests() {
	}
}
