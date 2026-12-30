package com.fiw.synapse.forge;

import com.fiw.synapse.AppliedSynapse;
import com.fiw.synapse.bus.RuleBusHost;
import com.fiw.synapse.filter.FilterContent;
import com.fiw.synapse.filter.KeyRuleFilter;
import com.fiw.synapse.filter.RuleFilterItem;
import com.fiw.synapse.filter.RuleFilterMenu;
import com.fiw.synapse.filter.RuleFilterPayload;
import com.fiw.synapse.machine.SynapseMenuBuilder;

import net.minecraft.world.item.Item;

import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TagsUpdatedEvent;
import net.minecraftforge.eventbus.api.IEventBus;

/** Registry entries and packets of the Rule Filter card. */
final class FilterRegistration {
	static void register(IEventBus bus) {
		FilterContent.item = Registers.item("rule_filter", RuleFilterItem::new,
				new Item.Properties().stacksTo(1));
		FilterContent.menu = Registers.menu("rule_filter", RuleFilterMenu::new);
		FilterContent.busMenu = Registers.MENUS.register("bus_rule_filter",
				() -> SynapseMenuBuilder.create(
						(SynapseMenuBuilder.TypedMenuFactory<RuleFilterMenu, RuleBusHost>) RuleFilterMenu::new,
						RuleBusHost.class)
						.withMenuTitle(host -> FilterContent.item.get().getDefaultInstance().getHoverName())
						.buildUnregistered(AppliedSynapse.id("bus_rule_filter")));
		Payloads.toServer(RuleFilterPayload.class, RuleFilterPayload.STREAM_CODEC);
		MinecraftForge.EVENT_BUS.addListener((TagsUpdatedEvent event) -> KeyRuleFilter.tagsChanged());
	}

	private FilterRegistration() {
	}
}
