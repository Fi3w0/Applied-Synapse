package com.fiw.synapse.gametest;

import static com.fiw.synapse.gametest.StockKeeperTests.check;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import com.fiw.synapse.AppliedSynapse;
import com.fiw.synapse.TabOrder;
import com.fiw.synapse.encrypted.EncryptedContent;
import com.fiw.synapse.ring.MeRingItem;
import com.fiw.synapse.stock.StockContent;

import net.minecraft.core.Registry;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/** The mod's creative tab, which every registration class adds its own items to. */
final class CreativeTabTests {
	/** Everything a player can hold is in the tab, and nothing of it leaks into the tabs of others. */
	static void holdsEveryItem(GameTestHelper helper) {
		CreativeModeTab tab = Loader.tab();
		List<ItemStack> content = TestCompat.shown(tab);
		Set<Item> shown = new HashSet<>();
		content.forEach(stack -> shown.add(stack.getItem()));
		List<Item> missing = Registry.ITEM.stream()
				.filter(CreativeTabTests::isOurs)
				.filter(item -> item != StockContent.patternItem.get() && !shown.contains(item))
				.toList();
		check(helper, missing.isEmpty(), "not in the creative tab: " + missing);

		List<Integer> places = content.stream()
				.map(stack -> TabOrder.place(Registry.ITEM.getKey(stack.getItem()))).toList();
		check(helper, places.equals(places.stream().sorted().toList()), "the tab is out of order: " + places);
		check(helper, places.stream().distinct().count() == TabOrder.places() && !places.contains(TabOrder.places()),
				"an item without a place in the tab, or a place without an item: " + places);

		List<ItemStack> rings = content.stream().filter(MeRingItem::isRing).toList();
		check(helper, rings.size() == 2 && energy(rings.get(0)) == 0 && energy(TestCompat.last(rings)) > 0,
				"not one empty and one charged ring: " + rings);
		check(helper, content.stream().filter(stack -> stack.is(EncryptedContent.item.get()))
				.allMatch(stack -> EncryptedContent.sealedCell.has(stack)), "an Encrypted Cell without a cell inside");
		check(helper, content.stream().noneMatch(stack -> stack.is(StockContent.patternItem.get())),
				"the Stock Keeper's inner pattern is in the tab");

		for (CreativeModeTab other : CreativeModeTab.TABS) {
			if (other != tab && other != CreativeModeTab.TAB_SEARCH && other != CreativeModeTab.TAB_HOTBAR
					&& other != CreativeModeTab.TAB_INVENTORY) {
				check(helper, TestCompat.shown(other).stream().map(ItemStack::getItem)
						.noneMatch(CreativeTabTests::isOurs), "our items are in " + other.getDisplayName().getString());
			}
		}
		helper.succeed();
	}

	private static double energy(ItemStack ring) {
		return ((MeRingItem) ring.getItem()).getAECurrentPower(ring);
	}

	private static boolean isOurs(Item item) {
		return Registry.ITEM.getKey(item).getNamespace().equals(AppliedSynapse.MOD_ID);
	}

	private CreativeTabTests() {
	}
}
