package com.fiw.synapse.forge;

import com.fiw.synapse.AppliedSynapse;
import com.fiw.synapse.terminal.EmitterEditPayload;
import com.fiw.synapse.terminal.EmitterListPayload;
import com.fiw.synapse.terminal.EmitterTerminalMenu;
import com.fiw.synapse.terminal.EmitterTerminalPart;
import com.fiw.synapse.terminal.TerminalContent;

import net.minecraftforge.eventbus.api.IEventBus;

/** Registry entries and network payloads for the ME Emitter Terminal. */
final class TerminalRegistration {
	private static final String NAME = "emitter_terminal";

	static void register(IEventBus bus) {
		TerminalContent.emitterTerminal = Registers.part(NAME, EmitterTerminalPart.class, EmitterTerminalPart::new);
		TerminalContent.emitterMenu = Registers.MENUS.register(NAME,
				() -> EmitterTerminalMenu.buildType(AppliedSynapse.id(NAME)));
		Payloads.toServer(EmitterEditPayload.class, EmitterEditPayload.STREAM_CODEC);
		Payloads.toClient(EmitterListPayload.class, EmitterListPayload.STREAM_CODEC);
	}

	private TerminalRegistration() {
	}
}
