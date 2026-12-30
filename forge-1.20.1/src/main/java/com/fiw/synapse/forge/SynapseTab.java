package com.fiw.synapse.forge;

import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

import com.fiw.synapse.TabOrder;
import com.fiw.synapse.stock.StockContent;

import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/** The mod's creative tab: every item, sorted by what it is for. */
public final class SynapseTab {
	private static final Map<Supplier<? extends Item>, Supplier<List<ItemStack>>> SPECIAL = new HashMap<>();

	/** Shows these stacks for an item that is more than its plain self, such as a charged tool. Or none. */
	public static void show(Supplier<? extends Item> item, Supplier<List<ItemStack>> stacks) {
		SPECIAL.put(item, stacks);
	}

	static CreativeModeTab build() {
		return CreativeModeTab.builder()
				.title(Component.translatable("itemGroup.applied_synapse"))
				.icon(() -> StockContent.block.get().asItem().getDefaultInstance())
				.displayItems((parameters, output) -> Registers.ITEMS.getEntries().stream()
						.sorted(Comparator.comparingInt(item -> TabOrder.place(item.getId())))
						.forEach(item -> output.acceptAll(
								SPECIAL.getOrDefault(item, () -> List.of(new ItemStack(item.get()))).get())))
				.build();
	}

	private SynapseTab() {
	}
}
