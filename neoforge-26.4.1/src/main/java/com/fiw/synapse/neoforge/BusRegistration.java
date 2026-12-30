package com.fiw.synapse.neoforge;

import com.fiw.synapse.AppliedSynapse;
import com.fiw.synapse.bus.BusContent;
import com.fiw.synapse.bus.PriorityBounds;
import com.fiw.synapse.bus.RuleBusHost;
import com.fiw.synapse.bus.RuleBusMenu;
import com.fiw.synapse.bus.RuleBusPayload;
import com.fiw.synapse.bus.RuleExportBusPart;
import com.fiw.synapse.bus.RuleImportBusPart;
import com.fiw.synapse.bus.RuleStorageBusPart;
import com.fiw.synapse.card.CardContent;
import com.fiw.synapse.filter.FilterContent;

import com.mojang.serialization.Codec;

import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.world.Nameable;
import net.minecraft.world.level.ItemLike;

import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModList;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;

import appeng.api.upgrades.Upgrades;
import appeng.core.definitions.AEItems;
import appeng.menu.implementations.MenuTypeBuilder;

/** Registry entries and card slots of the Rule buses. */
final class BusRegistration {
	private static final String GROUP = "group.applied_synapse.rule_bus";

	static void register(IEventBus bus) {
		BusContent.exportBus = Registers.part("me_rule_export_bus", RuleExportBusPart.class, RuleExportBusPart::new);
		BusContent.importBus = Registers.part("me_rule_import_bus", RuleImportBusPart.class, RuleImportBusPart::new);
		BusContent.storageBus = Registers.part("me_rule_storage_bus", RuleStorageBusPart.class, RuleStorageBusPart::new);
		BusContent.exportedBound = Registers.component("exported_priority_bound", Codec.BOOL, ByteBufCodecs.BOOL);
		BusContent.facedNetwork = CapabilityFacedNetwork::new;
		BusContent.menu = Registers.MENUS.register("rule_bus",
				() -> MenuTypeBuilder.create(RuleBusMenu::new, RuleBusHost.class)
						.withMenuTitle(host -> host instanceof Nameable part ? part.getName() : Component.empty())
						.buildUnregistered(AppliedSynapse.id("rule_bus")));
		bus.addListener(BusRegistration::setup);
		Payloads.toServer(bus, RuleBusPayload.TYPE, RuleBusPayload.STREAM_CODEC);
	}

	/** Which cards each bus takes. Only this mod's buses take the Rule Filter and the Regulator Card. */
	private static void setup(FMLCommonSetupEvent event) {
		PriorityBounds.init(ModList.get().getModContainerById("ae2")
				.map(container -> container.getModInfo().getVersion().toString()).orElse(null));
		event.enqueueWork(() -> {
			for (ItemLike bus : new ItemLike[] { BusContent.exportBus.get(), BusContent.importBus.get() }) {
				Upgrades.add(FilterContent.item.get(), bus, 1, GROUP);
				Upgrades.add(AEItems.SPEED_CARD, bus, 4, GROUP);
				Upgrades.add(AEItems.REDSTONE_CARD, bus, 1, GROUP);
			}
			Upgrades.add(FilterContent.item.get(), BusContent.storageBus.get(), 1, GROUP);
			for (ItemLike bus : new ItemLike[] { BusContent.exportBus.get(), BusContent.importBus.get(),
					BusContent.storageBus.get() }) {
				Upgrades.add(CardContent.regulator.get(), bus, 1, GROUP);
			}
		});
	}

	private BusRegistration() {
	}
}
