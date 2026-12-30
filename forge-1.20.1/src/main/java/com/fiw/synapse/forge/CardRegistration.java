package com.fiw.synapse.forge;

import com.fiw.synapse.AppliedSynapse;
import com.fiw.synapse.bus.RuleBusHost;
import com.fiw.synapse.card.CardContent;
import com.fiw.synapse.card.RegulatorCardItem;
import com.fiw.synapse.card.RegulatorMenu;
import com.fiw.synapse.card.RegulatorPayload;
import com.fiw.synapse.machine.SynapseMenuBuilder;

import net.minecraft.world.item.Item;

import net.minecraftforge.eventbus.api.IEventBus;

/** Registry entries and packets of the Regulator Card. Its bus slots are set in {@link BusRegistration}. */
final class CardRegistration {
	static void register(IEventBus bus) {
		CardContent.regulator = Registers.item("regulator_card", RegulatorCardItem::new,
				new Item.Properties().stacksTo(1));
		CardContent.regulatorMenu = Registers.menu("regulator_card", RegulatorMenu::new);
		CardContent.busRegulatorMenu = Registers.MENUS.register("bus_regulator_card",
				() -> SynapseMenuBuilder.create(
						(SynapseMenuBuilder.TypedMenuFactory<RegulatorMenu, RuleBusHost>) RegulatorMenu::new,
						RuleBusHost.class)
						.withMenuTitle(host -> CardContent.regulator.get().getDefaultInstance().getHoverName())
						.buildUnregistered(AppliedSynapse.id("bus_regulator_card")));
		Payloads.toServer(RegulatorPayload.class, RegulatorPayload.STREAM_CODEC);
	}

	private CardRegistration() {
	}
}
