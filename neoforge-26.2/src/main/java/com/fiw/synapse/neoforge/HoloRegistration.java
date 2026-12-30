package com.fiw.synapse.neoforge;

import com.fiw.synapse.holo.HoloContent;
import com.fiw.synapse.holo.HoloTerminalBlock;
import com.fiw.synapse.holo.HoloTerminalBlockEntity;

import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;

/** Registers the ME Holo Terminal block. */
final class HoloRegistration {
	private static final String NAME = "holo_terminal";

	static void register() {
		var machine = Registers.machine(NAME, HoloTerminalBlock::new, HoloTerminalBlockEntity::new,
				Registers.BLAST_RESISTANCE, state -> state.getValue(HoloTerminalBlock.POWERED) ? 10 : 0);
		HoloContent.block = machine.block();
		HoloContent.blockEntity = machine.entity();
		NeoForge.EVENT_BUS.addListener((ServerStoppedEvent event) -> HoloTerminalBlockEntity.clearCache());
	}

	private HoloRegistration() {
	}
}
