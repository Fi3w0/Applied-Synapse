package com.fiw.synapse.neoforge;

import net.minecraft.world.item.Item;
import com.fiw.synapse.AppliedSynapse;
import com.fiw.synapse.bus.RuleBusHost;
import com.fiw.synapse.card.CardContent;
import com.fiw.synapse.card.RegulatorCardItem;
import com.fiw.synapse.card.RegulatorMenu;
import com.fiw.synapse.card.RegulatorPayload;
import com.fiw.synapse.codec.LenientCodecs;
import com.fiw.synapse.core.RuleBusSettings;

import net.minecraft.network.codec.ByteBufCodecs;

import net.neoforged.bus.api.IEventBus;

import appeng.menu.implementations.MenuTypeBuilder;

/** Registry entries and packets of the Regulator Card. Its bus slots are set in {@link BusRegistration}. */
final class CardRegistration {
	static void register(IEventBus bus) {
		CardContent.regulatorLimit = Registers.component("regulator_limit",
				LenientCodecs.clampedInt(0, RegulatorCardItem.MAX_LIMIT), ByteBufCodecs.VAR_INT,
				RuleBusSettings.DEFAULT.regulatorDefault());
		CardContent.regulator = Registers.ITEMS.registerItem("regulator_card", RegulatorCardItem::new,
				new Item.Properties().stacksTo(1));
		CardContent.regulatorMenu = Registers.menu("regulator_card", RegulatorMenu::new);
		CardContent.busRegulatorMenu = Registers.MENUS.register("bus_regulator_card",
				() -> MenuTypeBuilder.create((MenuTypeBuilder.TypedMenuFactory<RegulatorMenu, RuleBusHost>) RegulatorMenu::new,
						RuleBusHost.class).withMenuTitle(host -> CardContent.regulator.get().getDefaultInstance().getHoverName())
						.buildUnregistered(AppliedSynapse.id("bus_regulator_card")));
		Payloads.toServer(bus, RegulatorPayload.TYPE, RegulatorPayload.STREAM_CODEC);
	}

	private CardRegistration() {
	}
}
