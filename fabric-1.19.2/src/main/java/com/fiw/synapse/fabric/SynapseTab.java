package com.fiw.synapse.fabric;

import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

import com.fiw.synapse.AppliedSynapse;
import com.fiw.synapse.TabOrder;
import com.fiw.synapse.stock.StockContent;

import net.fabricmc.fabric.api.client.itemgroup.FabricItemGroupBuilder;

import net.minecraft.core.Registry;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/** The mod's creative tab: every item, sorted by what it is for. */
public final class SynapseTab {
	private static final Map<Item, Supplier<List<ItemStack>>> SPECIAL = new HashMap<>();

	/** Shows these stacks for an item that is more than its plain self, such as a charged tool. Or none. */
	public static void show(Supplier<? extends Item> item, Supplier<List<ItemStack>> stacks) {
		SPECIAL.put(item.get(), stacks);
	}

	/** The game makes the key of its name from this id, so build.gradle gives our own that name on this loader. */
	public static final CreativeModeTab TAB = FabricItemGroupBuilder.create(AppliedSynapse.id("items"))
			.icon(() -> StockContent.block.get().asItem().getDefaultInstance())
			.appendItems((shown, tab) -> Registers.ITEMS.stream()
					.sorted(Comparator.comparingInt(item -> TabOrder.place(Registry.ITEM.getKey(item))))
					.forEach(item -> shown.addAll(SPECIAL.getOrDefault(item, () -> List.of(new ItemStack(item))).get())))
			.build();

	private SynapseTab() {
	}
}
