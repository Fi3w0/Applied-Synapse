package com.fiw.synapse.neoforge;

import com.fiw.synapse.census.CensusCommand;

import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/** Registers the network census admin command on NeoForge's game event bus. */
final class CensusRegistration {
	static void register() {
		NeoForge.EVENT_BUS.addListener(CensusRegistration::commands);
	}

	private static void commands(RegisterCommandsEvent event) {
		CensusCommand.register(event.getDispatcher());
	}

	private CensusRegistration() {
	}
}
