package com.fiw.synapse.neoforge;

import net.minecraft.world.item.Item;
import com.fiw.synapse.AppliedSynapse;
import com.fiw.synapse.bus.RuleBusHost;
import com.fiw.synapse.core.filter.RuleFilter;
import com.fiw.synapse.filter.FilterContent;
import com.fiw.synapse.filter.KeyRuleFilter;
import com.fiw.synapse.filter.RuleFilterCodecs;
import com.fiw.synapse.filter.RuleFilterItem;
import com.fiw.synapse.filter.RuleFilterMenu;
import com.fiw.synapse.filter.RuleFilterPayload;

import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.TagsUpdatedEvent;

import appeng.menu.implementations.MenuTypeBuilder;

/** Registry entries and packets of the Rule Filter card. */
final class FilterRegistration {
	static void register(IEventBus bus) {
		FilterContent.data = Registers.component("rule_filter", RuleFilterCodecs.CODEC, RuleFilterCodecs.STREAM_CODEC,
				RuleFilter.EMPTY);
		FilterContent.item = Registers.ITEMS.registerItem("rule_filter", RuleFilterItem::new,
				new Item.Properties().stacksTo(1));
		FilterContent.menu = Registers.menu("rule_filter", RuleFilterMenu::new);
		FilterContent.busMenu = Registers.MENUS.register("bus_rule_filter",
				() -> MenuTypeBuilder.create((MenuTypeBuilder.TypedMenuFactory<RuleFilterMenu, RuleBusHost>) RuleFilterMenu::new,
						RuleBusHost.class).withMenuTitle(host -> FilterContent.item.get().getDefaultInstance().getHoverName())
						.buildUnregistered(AppliedSynapse.id("bus_rule_filter")));
		Payloads.toServer(bus, RuleFilterPayload.TYPE, RuleFilterPayload.STREAM_CODEC);
		NeoForge.EVENT_BUS.addListener((TagsUpdatedEvent event) -> KeyRuleFilter.tagsChanged());
	}

	private FilterRegistration() {
	}
}
