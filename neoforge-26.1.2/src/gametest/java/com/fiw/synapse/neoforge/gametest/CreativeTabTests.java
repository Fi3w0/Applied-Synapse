package com.fiw.synapse.neoforge.gametest;

import static com.fiw.synapse.neoforge.gametest.StockKeeperTests.check;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import com.fiw.synapse.AppliedSynapse;
import com.fiw.synapse.encrypted.EncryptedContent;
import com.fiw.synapse.neoforge.SynapseTab;
import com.fiw.synapse.ring.MeRingItem;
import com.fiw.synapse.stock.StockContent;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/** The mod's creative tab, which every registration class adds its own items to. */
final class CreativeTabTests {
	/** Everything a player can hold is in the tab, and nothing of it leaks into the tabs of others. */
	static void holdsEveryItem(GameTestHelper helper) {
		var level = helper.getLevel();
		var parameters = new CreativeModeTab.ItemDisplayParameters(level.enabledFeatures(), true,
				level.registryAccess());
		CreativeModeTab tab = BuiltInRegistries.CREATIVE_MODE_TAB.getValue(SynapseTab.KEY);
		tab.buildContents(parameters);
		Set<Item> shown = new HashSet<>();
		tab.getDisplayItems().forEach(stack -> shown.add(stack.getItem()));
		List<Item> missing = BuiltInRegistries.ITEM.stream()
				.filter(CreativeTabTests::isOurs)
				.filter(item -> item != StockContent.patternItem.get() && !shown.contains(item))
				.toList();
		check(helper, missing.isEmpty(), "not in the creative tab: " + missing);

		List<Integer> places = tab.getDisplayItems().stream()
				.map(stack -> SynapseTab.place(BuiltInRegistries.ITEM.getKey(stack.getItem()))).toList();
		check(helper, places.equals(places.stream().sorted().toList()), "the tab is out of order: " + places);
		check(helper, places.stream().distinct().count() == SynapseTab.places() && !places.contains(SynapseTab.places()),
				"an item without a place in the tab, or a place without an item: " + places);

		List<ItemStack> rings = tab.getDisplayItems().stream().filter(MeRingItem::isRing).toList();
		check(helper, rings.size() == 2 && energy(rings.getFirst()) == 0 && energy(rings.getLast()) > 0,
				"not one empty and one charged ring: " + rings);
		check(helper, tab.getDisplayItems().stream().filter(stack -> stack.is(EncryptedContent.item.get()))
				.allMatch(stack -> stack.has(EncryptedContent.sealedCell.get())), "an Encrypted Cell without a cell inside");
		check(helper, tab.getDisplayItems().stream().noneMatch(stack -> stack.is(StockContent.patternItem.get())),
				"the Stock Keeper's inner pattern is in the tab");

		for (CreativeModeTab other : BuiltInRegistries.CREATIVE_MODE_TAB) {
			if (other != tab && other.getType() == CreativeModeTab.Type.CATEGORY) {
				try {
					other.buildContents(parameters);
				} catch (RuntimeException e) {
					// Another mod's own tab that cannot be built twice, like ExtendedAE's. What it holds is still checked.
					AppliedSynapse.LOGGER.info("Tab {} did not build: {}", other.getDisplayName().getString(), e.toString());
				}
				check(helper, other.getDisplayItems().stream().map(ItemStack::getItem)
						.noneMatch(CreativeTabTests::isOurs), "our items are in " + other.getDisplayName().getString());
			}
		}
		helper.succeed();
	}

	private static double energy(ItemStack ring) {
		return ((MeRingItem) ring.getItem()).getAECurrentPower(ring);
	}

	private static boolean isOurs(Item item) {
		return BuiltInRegistries.ITEM.getKey(item).getNamespace().equals(AppliedSynapse.MOD_ID);
	}

	private CreativeTabTests() {
	}
}
