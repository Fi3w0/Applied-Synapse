package com.fiw.synapse.filter;

import java.util.function.Supplier;

import com.fiw.synapse.ItemTagData;
import com.fiw.synapse.core.filter.RuleFilter;

import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.Item;

/** Registered objects of the Rule Filter. The loader module fills these in. */
public final class FilterContent {
	public static Supplier<Item> item;
	public static Supplier<MenuType<RuleFilterMenu>> menu;
	/** The same screen for a filter installed in a Rule bus. */
	public static Supplier<MenuType<RuleFilterMenu>> busMenu;
	public static final ItemTagData<RuleFilter> data = ItemTagData.lenient("rule_filter", RuleFilterCodecs.CODEC,
			RuleFilter.EMPTY);

	private FilterContent() {
	}
}
