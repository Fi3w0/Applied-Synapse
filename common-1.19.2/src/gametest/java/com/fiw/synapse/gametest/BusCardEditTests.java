package com.fiw.synapse.gametest;

import net.minecraft.world.phys.Vec3;
import static com.fiw.synapse.gametest.BusNetwork.BUS;
import static com.fiw.synapse.gametest.StockKeeperTests.check;

import com.fiw.synapse.bus.BusContent;
import com.fiw.synapse.bus.RuleImportBusPart;
import com.fiw.synapse.card.CardContent;
import com.fiw.synapse.card.RegulatorMenu;
import com.fiw.synapse.core.filter.Rule;
import com.fiw.synapse.core.filter.RuleKind;
import com.fiw.synapse.filter.FilterContent;
import com.fiw.synapse.filter.RuleFilterMenu;
import com.fiw.synapse.filter.RuleFilterPayload.Op;

import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;

import appeng.api.parts.IPartItem;
import appeng.api.stacks.AEItemKey;

/** The cards of a working Rule bus are edited from its screen, without taking them out. */
final class BusCardEditTests {
	@SuppressWarnings("unchecked")
	static void editsInstalledCards(GameTestHelper helper) {
		RuleImportBusPart bus = BusNetwork.build(helper, (IPartItem<RuleImportBusPart>) BusContent.importBus.get());
		bus.getUpgrades().addItems(new ItemStack(FilterContent.item.get()));
		bus.getUpgrades().addItems(new ItemStack(CardContent.regulator.get()));
		Player player = TestCompat.player(helper, GameType.SURVIVAL);
		player.setPos(Vec3.atCenterOf(helper.absolutePos(BUS)));
		var iron = AEItemKey.of(Items.IRON_INGOT);
		helper.startSequence().thenIdle(BusNetwork.BOOT_TICKS).thenExecute(() -> {
			// Read once with no rules, so the edit has to reach the bus's own copy.
			check(helper, !bus.installedFilter().allows(iron), "an empty filter allows iron");
			BusNetwork.chest(helper).setItem(0, new ItemStack(Items.IRON_INGOT, 64));

			var limit = new RegulatorMenu(CardContent.busRegulatorMenu.get(), 1, player.getInventory(), bus);
			check(helper, limit.stillValid(player), "the card's screen closes at once");
			limit.apply(10);
			check(helper, bus.regulatorLimit() == 10, "the bus still limits to " + bus.regulatorLimit());

			var rules = new RuleFilterMenu(FilterContent.busMenu.get(), 2, player.getInventory(), bus);
			rules.apply(Op.ADD, 0, Rule.of(RuleKind.TAG, "#" + Loader.TAGS + ":ingots", true));
			check(helper, bus.installedFilter().allows(iron), "the bus does not follow the new rule");

			// The card's slot gives nothing away.
			int card = rules.slots.size() - 1;
			check(helper, rules.getSlot(card).getItem().is(FilterContent.item.get()), "the client gets no card");
			for (ClickType input : new ClickType[] { ClickType.PICKUP, ClickType.QUICK_MOVE,
					ClickType.SWAP, ClickType.THROW }) {
				rules.clicked(card, 0, input, player);
			}
			check(helper, bus.getUpgrades().isInstalled(FilterContent.item.get()) && rules.getCarried().isEmpty()
					&& !player.getInventory().hasAnyMatching(stack -> stack.is(FilterContent.item.get())),
					"the installed card could be taken through its screen");
		}).thenWaitUntil(() -> check(helper, BusNetwork.stored(helper, bus, iron) == 54,
				"imported " + BusNetwork.stored(helper, bus, iron))).thenExecute(() -> {
					var rules = new RuleFilterMenu(FilterContent.busMenu.get(), 3, player.getInventory(), bus);
					player.setPos(player.position().add(50, 0, 0));
					check(helper, !rules.stillValid(player), "the screen stays open 50 blocks away");
					player.setPos(Vec3.atCenterOf(helper.absolutePos(BUS)));
					check(helper, rules.stillValid(player), "the screen closed next to the bus");
					TestCompat.clear(bus.getUpgrades());
					check(helper, !rules.stillValid(player), "the screen stays open without its card");
				}).thenSucceed();
	}

	private BusCardEditTests() {
	}
}
