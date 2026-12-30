package com.fiw.synapse.fabric;

import com.fiw.synapse.holo.HoloContent;
import com.fiw.synapse.holo.HoloTerminalBlock;
import com.fiw.synapse.holo.HoloTerminalBlockEntity;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;

/** Registers the ME Holo Terminal block. */
final class HoloRegistration {
	private static final String NAME = "holo_terminal";

	static void register() {
		var machine = Registers.machine(NAME, HoloTerminalBlock::new, HoloTerminalBlockEntity::new,
				Registers.BLAST_RESISTANCE, state -> state.getValue(HoloTerminalBlock.POWERED) ? 10 : 0);
		HoloContent.block = machine.block();
		HoloContent.blockEntity = machine.entity();
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> HoloTerminalBlockEntity.clearCache());
	}

	private HoloRegistration() {
	}
}
