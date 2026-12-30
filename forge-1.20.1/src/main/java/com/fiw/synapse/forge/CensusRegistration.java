package com.fiw.synapse.forge;

import com.fiw.synapse.census.CensusCommand;

import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.RegisterCommandsEvent;

/** Registers the network census admin command on Forge's game event bus. */
final class CensusRegistration {
	static void register() {
		MinecraftForge.EVENT_BUS.addListener(CensusRegistration::commands);
	}

	private static void commands(RegisterCommandsEvent event) {
		CensusCommand.register(event.getDispatcher());
	}

	private CensusRegistration() {
	}
}
