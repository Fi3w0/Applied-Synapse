package com.fiw.synapse.fabric;

import java.util.List;

import com.fiw.synapse.TabOrder;
import com.fiw.synapse.AppliedSynapse;
import com.fiw.synapse.PartAppearance;
import com.fiw.synapse.config.ConfigWrites;
import com.fiw.synapse.config.ServerConfig;
import com.fiw.synapse.fabric.client.AppliedSynapseFabricClient;
import com.fiw.synapse.fabric.crafting.WatchdogRegistration;
import com.fiw.synapse.fabric.emitter.EmitterRegistration;
import com.fiw.synapse.fabric.integration.AddonAdapters;
import com.fiw.synapse.fabric.ring.PylonRegistration;
import com.fiw.synapse.fabric.ring.RingRegistration;
import com.fiw.synapse.fabric.security.SecurityRegistration;
import com.fiw.synapse.machine.NetworkBlockEntity;
import com.fiw.synapse.machine.SynapseMenuBuilder;

import fuzs.forgeconfigapiport.api.config.v2.ForgeConfigRegistry;
import fuzs.forgeconfigapiport.api.config.v2.ModConfigEvents;

import net.fabricmc.api.EnvType;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerChunkEvents;
import net.fabricmc.loader.api.FabricLoader;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.inventory.MenuType;

import net.minecraftforge.fml.config.ModConfig;

import appeng.api.IAEAddonEntrypoint;
import appeng.menu.AEBaseMenu;

/** Fabric entry point, called by AE2 when its own items are there. Registration and event wiring only. */
public final class AppliedSynapseFabric implements IAEAddonEntrypoint {
	@Override
	public void onAe2Initialized() {
		AppliedSynapse.init();
		SynapseMenuBuilder.init(new SynapseMenuBuilder.MenuTypeFactory() {
			@Override
			public <M extends AEBaseMenu> MenuType<M> create(SynapseMenuBuilder.ClientFactory<M> factory) {
				return Menus.type(factory);
			}
		}, Menus::open);
		PartAppearance.register();
		Payloads.init();
		ModConfigEvents.loading(AppliedSynapse.MOD_ID).register(ConfigWrites::guard);
		ForgeConfigRegistry.INSTANCE.register(AppliedSynapse.MOD_ID, ModConfig.Type.SERVER, ServerConfig.define());
		// Not Fabric's event for block entities, which also comes for one that is taken away.
		ServerChunkEvents.CHUNK_UNLOAD.register((level, chunk) -> List.copyOf(chunk.getBlockEntities().values()).forEach(entity -> {
			if (entity instanceof NetworkBlockEntity machine) {
				machine.onChunkUnloaded();
			}
		}));
		StockRegistration.register();
		FilterRegistration.register();
		CardRegistration.register();
		BusRegistration.register();
		EmitterRegistration.register();
		WatchdogRegistration.register();
		AnchorRegistration.register();
		WrenchRegistration.register();
		CensusRegistration.register();
		FarmingRegistration.register();
		SecurityRegistration.register();
		RingRegistration.register();
		PylonRegistration.register();
		TerminalRegistration.register();
		P2PRegistration.register();
		CraftingQueueRegistration.register();
		ScannerRegistration.register();
		HoloRegistration.register();
		PlushRegistration.register();
		AdminRegistration.register();
		AddonAdapters.register();
		Registry.register(BuiltInRegistries.CREATIVE_MODE_TAB, TabOrder.KEY, SynapseTab.build());
		if (FabricLoader.getInstance().getEnvironmentType() == EnvType.CLIENT) {
			AppliedSynapseFabricClient.register();
		}
	}
}
