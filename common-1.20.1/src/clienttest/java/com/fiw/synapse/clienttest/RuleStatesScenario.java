package com.fiw.synapse.clienttest;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

import com.fiw.synapse.gametest.Loader;
import com.fiw.synapse.bus.BusContent;
import com.fiw.synapse.bus.RuleBusHost;
import com.fiw.synapse.bus.RuleBusMenu;
import com.fiw.synapse.card.CardContent;
import com.fiw.synapse.client.bus.RuleBusScreen;
import com.fiw.synapse.client.filter.RuleFilterScreen;
import com.fiw.synapse.core.filter.Rule;
import com.fiw.synapse.core.filter.RuleFilter;
import com.fiw.synapse.core.filter.RuleKind;
import com.fiw.synapse.filter.FilterContent;
import com.fiw.synapse.filter.RuleFilterItem;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import appeng.core.definitions.AEItems;

/**
 * What the Rule Filter and the buses say when something is off: a rule that cannot be read, a deny
 * rule, an item without tags, a full list; and a bus that lets everything through, that has a limit, or
 * whose priority bound this AE2 does not allow.
 */
final class RuleStatesScenario implements ClientScenario {
	private static final String FILTER = "gui.applied_synapse.rule_filter.";
	private static final String BUS = "gui.applied_synapse.rule_bus.";
	private static final int LIMIT = 9_999_999;

	@Override
	public String name() {
		return "rule_states";
	}

	@Override
	public void run(TestClient test) {
		filter(test);
		bus(test, "import", BusContent.importBus);
		bus(test, "storage", BusContent.storageBus);
	}

	private static void filter(TestClient test) {
		test.onServer(server -> {
			PartRig.build(server, appeng.core.definitions.AEParts.TERMINAL::asItem);
			PartRig.hold(server, new ItemStack(FilterContent.item.get()));
			var inventory = PartRig.player(server).getInventory();
			inventory.setItem(9, new ItemStack(untagged()));
			inventory.setItem(10, new ItemStack(Items.IRON_INGOT));
		});
		test.waitTicks(10);
		ScreenChecks.openByUse(test, RuleFilterScreen.class);
		pick(test, 9);
		ScreenChecks.shoot(test, "no_tags");
		expect(test, Component.translatable(FILTER + "no_tags"));

		ScreenChecks.press(test, FILTER + "new_allow");
		PartScreenScenario.fill(test, 0, "#" + Loader.TAGS + ":ingots &");
		ScreenChecks.press(test, "+");
		test.waitServer("a deny rule that cannot be read", server -> {
			var rules = RuleFilterItem.filter(PartRig.player(server).getMainHandItem()).rules();
			return rules.size() == 1 && !rules.get(0).allow() && rules.get(0).error() != null;
		});
		test.waitTicks(3);
		ScreenChecks.shoot(test, "unreadable");
		int[] row = test.client(() -> {
			var screen = (RuleFilterScreen) test.minecraft.screen;
			return new int[] { Panel.left(screen) + 130, Panel.top(screen) + 37 };
		});
		test.input.move(row[0], row[1]);
		test.screenshot("unreadable_tip");
		expect(test, Component.translatable(FILTER + "error", Component.translatable(FILTER + "error.tag_missing"),
				("#" + Loader.TAGS + ":ingots &").length() + 1));

		noNamespace(test);
		misspelled(test);

		// Sixteen rules from elsewhere: a click on a tag says why it is not added.
		test.onServer(server -> {
			List<Rule> rules = new ArrayList<>();
			for (int i = 0; i < RuleFilter.MAX_RULES; i++) {
				rules.add(Rule.of(RuleKind.MOD, "mod_" + i, i % 2 == 0));
			}
			RuleFilterItem.setFilter(PartRig.player(server).getMainHandItem(), new RuleFilter(rules, true));
		});
		test.waitClient("a full list", () -> ((RuleFilterScreen) test.minecraft.screen).getMenu().filter().isFull());
		pick(test, 10);
		ScreenChecks.clickPanel(test, 40, 52 + 6);
		test.waitTicks(3);
		ScreenChecks.shoot(test, "full");
		expect(test, Component.translatable(FILTER + "full", RuleFilter.MAX_RULES));
		ScreenChecks.close(test);
		test.onServer(server -> PartRig.player(server).getInventory().clearContent());
	}

	/** Two dots are the one namespace Minecraft refuses, by throwing: the list of rules must not hand it over. */
	private static void noNamespace(TestClient test) {
		PartScreenScenario.fill(test, 0, "#..:stone");
		ScreenChecks.press(test, "+");
		test.waitClient("the rule with two dots", () -> ((RuleFilterScreen) test.minecraft.screen).getMenu().filter()
				.rules().size() == 2);
		hoverRule(test, 1);
		expect(test, Component.translatable(FILTER + "error", Component.translatable(FILTER + "error.unexpected", "."), 2));
	}

	/** Rules that read well and name nothing in the game are red and say so; the right ones are not. */
	private static void misspelled(TestClient test) {
		test.onServer(server -> RuleFilterItem.setFilter(PartRig.player(server).getMainHandItem(),
				new RuleFilter(List.of(Rule.of(RuleKind.ITEM, "iron_ignot", true), Rule.of(RuleKind.MOD, "minecraf", true),
						Rule.of(RuleKind.TAG, "#" + Loader.TAGS + ":ingots | #" + Loader.TAGS + ":ingot", true), Rule.of(RuleKind.COMPONENT, "custom_nam", true),
						Rule.of(RuleKind.ITEM, "iron_ingot", true), Rule.of(RuleKind.MOD, "minecraft", true),
						Rule.of(RuleKind.TAG, "#" + Loader.TAGS + ":ingots | #" + Loader.TAGS + ":nothing/*", true)), false)));
		test.waitClient("the misspelled rules", () -> ((RuleFilterScreen) test.minecraft.screen).getMenu().filter()
				.rules().size() == 7);
		// Minecraft 1.20.1 has no list of data names, so a wrong one of those cannot be told.
		String[] unknown = { "item", "mod", "tag" };
		for (int i = 0; i < unknown.length; i++) {
			hoverRule(test, i);
			ScreenChecks.insideWindow(test);
			if (i == 0) {
				test.screenshot("misspelled");
			}
			expect(test, Component.translatable(FILTER + "unknown." + unknown[i], "#" + Loader.TAGS + ":ingot"));
		}
		hoverRule(test, 4);
		int wrong = test.client(() -> LayoutChecks.color(test, Component.translatable(FILTER + "kind.item").getString() + " iron_ignot"));
		int right = test.client(() -> LayoutChecks.color(test, Component.translatable("item.minecraft.iron_ingot").getString()));
		test.check(wrong != right, "a misspelled rule looks like a good one");
	}

	private static void hoverRule(TestClient test, int row) {
		int[] at = test.client(() -> {
			var screen = (RuleFilterScreen) test.minecraft.screen;
			return new int[] { Panel.left(screen) + 130, Panel.top(screen) + 37 + 12 * row };
		});
		test.input.move(at[0], at[1]);
		test.waitTicks(3);
	}

	/** A bus whose filter has no rules and lets the rest through moves everything: nothing on it is wrong. */
	private static void bus(TestClient test, String kind, Supplier<? extends Item> part) {
		PartRig.swap(test, part);
		test.onServer(server -> {
			ItemStack filter = new ItemStack(FilterContent.item.get());
			RuleFilterItem.setFilter(filter, RuleFilter.EMPTY.withInvert(true));
			ItemStack regulator = new ItemStack(CardContent.regulator.get());
			CardContent.regulatorLimit.set(regulator, LIMIT);
			var upgrades = ((RuleBusHost) PartRig.part(server)).getUpgrades();
			upgrades.addItems(filter);
			upgrades.addItems(regulator);
			upgrades.addItems(AEItems.REDSTONE_CARD.stack());
		});
		ScreenChecks.openByUse(test, RuleBusScreen.class);
		test.waitClient("the cards", () -> menu(test).regulator == LIMIT && menu(test).elseAllow);
		ScreenChecks.shoot(test, kind + "_all_allowed");
		expect(test, Component.translatable(BUS + "else_allow"));
		expect(test, Component.translatable(BUS + "regulator." + kind, LIMIT));
		Component rules = Component.translatable(BUS + "filter", 0);
		int open = test.client(() -> LayoutChecks.color(test, rules.getString()));
		// The same filter that denies the rest moves nothing: that one is worth a warning.
		test.client(() -> menu(test).elseAllow = false);
		test.waitTicks(2);
		int shut = test.client(() -> LayoutChecks.color(test, rules.getString()));
		test.check(open != shut, kind + " bus: no rules look the same whether everything or nothing moves");
		int plain = test.client(() -> LayoutChecks.color(test, Component.translatable(BUS + "else_deny").getString()));
		test.check(open == plain, kind + " bus: a filter that lets everything through looks like a fault");
		if (menu(test).boundState != RuleBusMenu.BOUND_NONE) {
			test.client(() -> menu(test).boundState = RuleBusMenu.BOUND_UNAVAILABLE);
			test.waitTicks(2);
			ScreenChecks.shoot(test, kind + "_no_bound");
			expect(test, Component.translatable(BUS + "bound_unavailable"));
		}
		ScreenChecks.close(test);
	}

	private static RuleBusMenu menu(TestClient test) {
		return ((RuleBusScreen) test.minecraft.screen).getMenu();
	}

	/** Clicks the item in an inventory slot, then the picker, and puts the item back. */
	private static void pick(TestClient test, int inventorySlot) {
		int[] at = test.client(() -> {
			var menu = ((RuleFilterScreen) test.minecraft.screen).getMenu();
			var slot = menu.slots.stream().filter(s -> s.container == test.minecraft.player.getInventory()
					&& s.getContainerSlot() == inventorySlot).findFirst().orElseThrow();
			return new int[] { slot.x + 8, slot.y + 8 };
		});
		ScreenChecks.clickPanel(test, at[0], at[1]);
		ScreenChecks.clickPanel(test, 16, 28);
		ScreenChecks.clickPanel(test, at[0], at[1]);
		test.waitTicks(3);
	}

	private static Item untagged() {
		return BuiltInRegistries.ITEM.stream().filter(item -> item != Items.AIR
				&& new ItemStack(item).getItemHolder().tags().findAny().isEmpty()).findFirst().orElseThrow();
	}

	static void expect(TestClient test, Component text) {
		test.check(test.client(() -> LayoutChecks.uncut(test, text.getString())),
				"not to be read on the screen: \"" + text.getString() + "\"");
	}
}
