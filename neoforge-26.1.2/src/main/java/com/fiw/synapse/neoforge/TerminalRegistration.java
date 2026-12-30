package com.fiw.synapse.neoforge;

import com.fiw.synapse.AppliedSynapse;
import com.fiw.synapse.terminal.EmitterEditPayload;
import com.fiw.synapse.terminal.EmitterListPayload;
import com.fiw.synapse.terminal.EmitterTerminalMenu;
import com.fiw.synapse.terminal.EmitterTerminalPart;
import com.fiw.synapse.terminal.TerminalContent;

import net.neoforged.bus.api.IEventBus;

/** Registry entries and network payloads for the ME Emitter Terminal. */
final class TerminalRegistration {
	private static final String NAME = "emitter_terminal";

	static void register(IEventBus bus) {
		TerminalContent.emitterTerminal = Registers.part(NAME, EmitterTerminalPart.class, EmitterTerminalPart::new);
		TerminalContent.emitterMenu = Registers.MENUS.register(NAME,
				() -> EmitterTerminalMenu.buildType(AppliedSynapse.id(NAME)));
		Payloads.toServer(bus, EmitterEditPayload.TYPE, EmitterEditPayload.STREAM_CODEC);
		Payloads.toClient(bus, EmitterListPayload.TYPE, EmitterListPayload.STREAM_CODEC);
	}

	private TerminalRegistration() {
	}
}
