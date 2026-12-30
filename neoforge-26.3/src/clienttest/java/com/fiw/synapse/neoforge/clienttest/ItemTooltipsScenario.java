package com.fiw.synapse.neoforge.clienttest;

import java.util.ArrayList;
import java.util.List;

import com.fiw.synapse.AppliedSynapse;

import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

import com.mojang.blaze3d.platform.InputConstants;

/**
 * The tooltip of every item of ours under the pointer: no raw lang keys, no line wider than the
 * window has room for, and a picture of each.
 */
final class ItemTooltipsScenario implements ClientScenario {
	/** The slots of the main inventory in the inventory screen's menu. */
	private static final int FIRST = 9;
	private static final int COUNT = 27;

	@Override
	public String name() {
		return "item_tooltips";
	}

	@Override
	public void run(TestClient test) {
		List<Item> items = BuiltInRegistries.ITEM.stream()
				.filter(item -> BuiltInRegistries.ITEM.getKey(item).getNamespace().equals(AppliedSynapse.MOD_ID)).toList();
		List<String> faults = new ArrayList<>();
		for (int from = 0; from < items.size(); from += COUNT) {
			List<Item> page = items.subList(from, Math.min(items.size(), from + COUNT));
			test.onServer(server -> {
				var inventory = PartRig.player(server).getInventory();
				for (int i = 0; i < COUNT; i++) {
					inventory.setItem(FIRST + i, i < page.size() ? new ItemStack(page.get(i)) : ItemStack.EMPTY);
				}
			});
			test.waitTicks(10);
			test.input.key(InputConstants.KEY_E);
			test.waitClient("the inventory", () -> test.minecraft.gui.screen() instanceof InventoryScreen);
			for (int i = 0; i < page.size(); i++) {
				faults.addAll(read(test, page.get(i)));
				int slot = FIRST + i;
				int[] at = test.client(() -> {
					var screen = (InventoryScreen) test.minecraft.gui.screen();
					var place = screen.getMenu().getSlot(slot);
					return new int[] { screen.getLeftPos() + place.x + 8, screen.getTopPos() + place.y + 8 };
				});
				test.input.move(at[0], at[1]);
				test.screenshot(BuiltInRegistries.ITEM.getKey(page.get(i)).getPath());
			}
			ScreenChecks.close(test);
		}
		test.check(faults.isEmpty(), "tooltips: " + String.join("; ", faults));
	}

	private static List<String> read(TestClient test, Item item) {
		return test.client(() -> {
			List<String> faults = new ArrayList<>();
			var minecraft = test.minecraft;
			var lines = new ItemStack(item).getTooltipLines(Item.TooltipContext.of(minecraft.level), minecraft.player,
					TooltipFlag.NORMAL);
			for (var line : lines) {
				String text = line.getString();
				String fault = OwnLabels.fault(text);
				if (fault != null) {
					faults.add(item + ": \"" + text + "\" " + fault);
				}
			}
			return faults;
		});
	}
}
