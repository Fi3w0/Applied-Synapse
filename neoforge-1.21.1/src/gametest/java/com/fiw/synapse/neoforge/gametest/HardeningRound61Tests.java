package com.fiw.synapse.neoforge.gametest;

import static com.fiw.synapse.neoforge.gametest.StockKeeperTests.check;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import com.fiw.synapse.bus.BusContent;
import com.fiw.synapse.bus.RuleExportBusPart;
import com.fiw.synapse.core.filter.Rule;
import com.fiw.synapse.core.filter.RuleKind;
import com.fiw.synapse.core.filter.RuleSyntaxException;
import com.fiw.synapse.core.filter.TagExpression;
import com.fiw.synapse.core.filter.TagIds;
import com.fiw.synapse.stock.StockContent;
import com.fiw.synapse.stock.StockKeeperBlockEntity;
import com.fiw.synapse.stock.StockKeeperMenu;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;

import appeng.api.config.Actionable;
import appeng.api.stacks.AEItemKey;
import appeng.blockentity.networking.EnergyCellBlockEntity;
import appeng.core.definitions.AEBlocks;

/** Hardening round 61: odd ids in rules, a price near zero and a stock nobody can count. */
final class HardeningRound61Tests {
	private static final AEItemKey IRON = AEItemKey.of(Items.IRON_INGOT);
	private static final BlockPos POWER = new BlockPos(0, 1, 1);

	/** The Rule Filter's screen looks up what a rule names, and Minecraft throws on what is no id. */
	static void everyRuleThatReadsNamesAnId(GameTestHelper helper) {
		List<String> wrong = new ArrayList<>();
		for (String text : texts("a.:/-", 5)) {
			for (RuleKind kind : List.of(RuleKind.ITEM, RuleKind.COMPONENT)) {
				Rule rule = Rule.of(kind, text, true);
				if (rule.error() == null && ResourceLocation.tryParse(TagIds.withNamespace(rule.text())) == null) {
					wrong.add(rule.toString());
				}
			}
			try {
				for (String tag : TagExpression.parse("#" + text).tags()) {
					if (ResourceLocation.tryParse(tag) == null) {
						wrong.add("tag " + tag);
					}
				}
			} catch (RuleSyntaxException refused) {
				// The rule says so itself.
			}
		}
		check(helper, wrong.isEmpty(), wrong.size() + " rules read well but name no id, such as "
				+ wrong.stream().limit(5).toList());
		helper.succeed();
	}

	/** Every text of one to {@code longest} of these characters. */
	private static List<String> texts(String characters, int longest) {
		List<String> all = new ArrayList<>();
		List<String> last = List.of("");
		for (int length = 1; length <= longest; length++) {
			List<String> next = new ArrayList<>();
			for (String start : last) {
				for (char c : characters.toCharArray()) {
					next.add(start + c);
				}
			}
			all.addAll(next);
			last = next;
		}
		return all;
	}

	/** AE2 hands out nothing when asked for less than a millionth of an AE, which is not a network without power. */
	static void aTinyPriceStopsNoBus(GameTestHelper helper) {
		RuleExportBusPart bus = BusNetwork.build(helper, BusContent.exportBus.get());
		// A creative cell hands out any amount, however small.
		helper.setBlock(POWER, AEBlocks.ENERGY_CELL.block());
		EnergyCellBlockEntity.class.cast(helper.getBlockEntity(POWER)).injectAEPower(100_000, Actionable.MODULATE);
		helper.startSequence().thenIdle(BusNetwork.BOOT_TICKS).thenExecute(() -> {
			BusNetwork.insert(helper, bus, IRON, 3);
			for (double price : new double[] { 0.0, Double.MIN_VALUE, 1e-7 }) {
				int before = BusNetwork.inChest(helper, Items.IRON_INGOT);
				ConfigFile.with(Map.of("rule_buses.energy_per_item", price, "rule_buses.operations_multiplier", 1), () -> {
					bus.getUpgrades().addItems(BusNetwork.filterCard(false, Rule.of(RuleKind.ITEM, "iron_ingot", true)));
					bus.tickingRequest(bus.getMainNode().getNode(), 5);
					bus.getUpgrades().setItemDirect(0, ItemStack.EMPTY);
				});
				int sent = BusNetwork.inChest(helper, Items.IRON_INGOT) - before;
				check(helper, sent == 1, "at " + price + " AE an item the bus sent " + sent + " of 1");
			}
		}).thenSucceed();
	}

	/** Two bottomless storages add up below zero in AE2's list. The screen said the network had none. */
	static void keeperScreenShowsAWrappedStock(GameTestHelper helper) {
		RingRig rig = RingRig.build(helper);
		BlockPos at = RingRig.DRIVE.east();
		helper.setBlock(at, StockContent.block.get());
		StockKeeperBlockEntity keeper = StockKeeperBlockEntity.class.cast(helper.getBlockEntity(at));
		Player viewer = helper.makeMockPlayer(GameType.SURVIVAL);
		helper.startSequence().thenIdle(RingRig.BOOT_TICKS).thenExecute(() -> {
			ListedStorage.mount(rig.grid(), IRON, Long.MAX_VALUE, Long.MAX_VALUE);
			keeper.setRuleItem(0, IRON);
		}).thenIdle(2).thenExecute(() -> {
			check(helper, rig.stored(IRON) < 0, "the list did not wrap: " + rig.stored(IRON));
			var menu = (StockKeeperMenu) keeper.createMenu(1, viewer.getInventory(), viewer);
			menu.broadcastChanges();
			check(helper, menu.loose(0) == Integer.MAX_VALUE, "the screen shows " + menu.loose(0));
		}).thenSucceed();
	}

	private HardeningRound61Tests() {
	}
}
