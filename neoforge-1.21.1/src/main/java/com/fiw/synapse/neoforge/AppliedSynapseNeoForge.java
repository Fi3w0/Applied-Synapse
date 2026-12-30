package com.fiw.synapse.neoforge;

import com.fiw.synapse.PartAppearance;
import com.fiw.synapse.AppliedSynapse;
import com.fiw.synapse.neoforge.crafting.WatchdogRegistration;
import com.fiw.synapse.neoforge.emitter.EmitterRegistration;
import com.fiw.synapse.neoforge.integration.AddonAdapters;
import com.fiw.synapse.neoforge.ring.PylonRegistration;
import com.fiw.synapse.neoforge.ring.RingRegistration;
import com.fiw.synapse.neoforge.security.SecurityRegistration;

import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;

/** NeoForge entry point. Registration and event wiring only: no game logic here. */
@Mod(AppliedSynapse.MOD_ID)
public final class AppliedSynapseNeoForge {
	public AppliedSynapseNeoForge(IEventBus modEventBus, ModContainer modContainer) {
		AppliedSynapse.init();
		PartAppearance.register();
		ServerConfig.register(modContainer);
		StockRegistration.register(modEventBus);
		FilterRegistration.register(modEventBus);
		BusRegistration.register(modEventBus);
		CardRegistration.register(modEventBus);
		EmitterRegistration.register();
		WatchdogRegistration.register();
		AnchorRegistration.register();
		WrenchRegistration.register();
		CensusRegistration.register();
		FarmingRegistration.register(modEventBus);
		SecurityRegistration.register(modEventBus);
		RingRegistration.register(modEventBus);
		PylonRegistration.register();
		TerminalRegistration.register(modEventBus);
		P2PRegistration.register(modEventBus);
		CraftingQueueRegistration.register(modEventBus);
		ScannerRegistration.register(modEventBus);
		HoloRegistration.register();
		PlushRegistration.register();
		AdminRegistration.register();
		WrenchEvents.register();
		AddonAdapters.register();
		Registers.register(modEventBus);
	}
}
