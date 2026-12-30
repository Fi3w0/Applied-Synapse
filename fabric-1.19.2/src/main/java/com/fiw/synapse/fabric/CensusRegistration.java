package com.fiw.synapse.fabric;

import com.fiw.synapse.census.CensusCommand;

import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;

/** Registers the network census admin command . */
final class CensusRegistration {
	static void register() {
		CommandRegistrationCallback.EVENT.register((dispatcher, access, side) -> CensusCommand.register(dispatcher));
	}

	private CensusRegistration() {
	}
}
