package com.fiw.synapse.neoforge.clienttest;

import com.mojang.blaze3d.platform.InputConstants;

import com.fiw.synapse.client.filter.RuleFilterScreen;
import com.fiw.synapse.core.filter.RuleKind;
import com.fiw.synapse.filter.FilterContent;
import com.fiw.synapse.filter.RuleFilterItem;

import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * The Rule Filter with a picked item: rules made from a clicked tag, the item, its mod and a
 * typed tag that survives a change of window size; then a list longer than the panel.
 */
final class FullRulesScenario implements ClientScenario {
	@Override
	public String name() {
		return "rule_filter_full";
	}

	@Override
	public void run(TestClient test) {
		test.onServer(server -> {
			PartRig.build(server, appeng.core.definitions.AEParts.TERMINAL::asItem);
			PartRig.lookAt(server, -60.0F);
			var inventory = PartRig.player(server).getInventory();
			inventory.setSelectedSlot(0);
			inventory.setItem(0, new ItemStack(FilterContent.item.get()));
			inventory.setItem(9, new ItemStack(Items.DIAMOND_PICKAXE));
		});
		test.waitClient("the filter in hand",
				() -> test.minecraft.player.getMainHandItem().is(FilterContent.item.get()));
		test.input.click(TestInput.RIGHT);
		test.waitClient("the Rule Filter", () -> test.minecraft.gui.screen() instanceof RuleFilterScreen);

		int[] pickaxe = test.client(() -> {
			Slot slot = ((RuleFilterScreen) test.minecraft.gui.screen()).getMenu().slots.stream()
					.filter(s -> s.index > 0 && s.getItem().is(Items.DIAMOND_PICKAXE)).findFirst().orElseThrow();
			return new int[] { slot.x + 8, slot.y + 8 };
		});
		ScreenChecks.clickPanel(test, pickaxe[0], pickaxe[1]);
		ScreenChecks.clickPanel(test, 16, 28);
		ScreenChecks.clickPanel(test, pickaxe[0], pickaxe[1]);
		test.waitClient("the picked item", () -> ((RuleFilterScreen) test.minecraft.gui.screen()).getMenu().pickerItem()
				.is(Items.DIAMOND_PICKAXE));
		ScreenChecks.clickPanel(test, 40, 52 + 6);
		waitRules(test, 1, RuleKind.TAG);
		ScreenChecks.press(test, "gui.applied_synapse.rule_filter.from_item");
		waitRules(test, 2, RuleKind.ITEM);
		ScreenChecks.press(test, "gui.applied_synapse.rule_filter.from_mod");
		waitRules(test, 3, RuleKind.MOD);

		// The same item again: nothing happens but a word about it.
		ScreenChecks.press(test, "gui.applied_synapse.rule_filter.from_item");
		test.waitTicks(3);
		test.input.move(1, 1);
		test.screenshot("repeated");
		PartScreenScenario.fill(test, 0, "minecraft");
		cycleKind(test, 2);
		test.input.key(InputConstants.KEY_RETURN);
		test.waitTicks(5);
		test.check(test.client(() -> ScreenChecks.fields(test).getFirst().getValue()).equals("minecraft"),
				"a repeated rule threw the typed text away");
		cycleKind(test, 6);
		waitRules(test, 3, RuleKind.MOD);
		PartScreenScenario.fill(test, 0, "#c:ingots");
		test.rebuildScreen();
		ScreenChecks.press(test, "+");
		waitRules(test, 4, RuleKind.TAG);

		for (int i = 0; i < 12; i++) {
			PartScreenScenario.fill(test, 0, "#c:storage_blocks/a_long_tag_" + i);
			test.input.key(InputConstants.KEY_RETURN);
		}
		waitRules(test, 16, RuleKind.TAG);
		test.input.move(1, 1);
		test.screenshot("rules");
		// The first row: its allow mark, then its cross.
		ScreenChecks.clickPanel(test, 109, 37);
		test.waitServer("the first rule denied", server -> !RuleFilterItem
				.filter(PartRig.player(server).getMainHandItem()).rules().getFirst().allow());
		ScreenChecks.clickPanel(test, 231, 37);
		test.waitServer("the first rule gone", server -> RuleFilterItem
				.filter(PartRig.player(server).getMainHandItem()).rules().size() == 15);
		// What happens to everything else: allowed, then denied again.
		for (boolean allowed : new boolean[] { true, false }) {
			ScreenChecks.press(test, "gui.applied_synapse.rule_filter." + (allowed ? "else_deny" : "else_allow"));
			test.waitServer("everything else " + (allowed ? "allowed" : "denied"), server -> RuleFilterItem
					.filter(PartRig.player(server).getMainHandItem()).invert() == allowed);
			test.waitTicks(3);
		}

		// The help button opens our guide, and leaving it returns here.
		int[] help = test.client(() -> test.minecraft.gui.screen().children().stream()
				.filter(appeng.client.gui.widgets.OpenGuideButton.class::isInstance)
				.map(net.minecraft.client.gui.components.AbstractWidget.class::cast)
				.filter(button -> button.isVisible()).findFirst()
				.map(button -> new int[] { button.getX() + 8, button.getY() + 8 }).orElseThrow());
		test.input.clickAt(help[0], help[1]);
		test.waitClient("the guide", () -> test.minecraft.gui.screen() != null
				&& test.minecraft.gui.screen().getClass().getName().startsWith("guideme."));
		test.waitTicks(5);
		test.input.move(1, 1);
		test.screenshot("help");
		test.input.key(InputConstants.KEY_ESCAPE);
		test.waitClient("the Rule Filter again", () -> test.minecraft.gui.screen() instanceof RuleFilterScreen);
		test.input.key(InputConstants.KEY_ESCAPE);
		test.waitClient("the screen to close", () -> test.minecraft.gui.screen() == null);
	}

	/** Presses the button with the kind of the new rule, then goes back to the text field. */
	private static void cycleKind(TestClient test, int times) {
		for (int i = 0; i < times; i++) {
			ScreenChecks.clickPanel(test, 100, 134);
		}
		ScreenChecks.clickPanel(test, 142, 134);
		test.waitClient("focus on the rule text", () -> ScreenChecks.fields(test).getFirst().isFocused());
	}

	private static void waitRules(TestClient test, int count, RuleKind last) {
		test.waitServer(count + " rules, the last a " + last, server -> {
			var rules = RuleFilterItem.filter(PartRig.player(server).getMainHandItem()).rules();
			return rules.size() == count && rules.getLast().kind() == last;
		});
		test.waitTicks(3);
	}
}
