package com.fiw.synapse.neoforge.emitter;

import com.fiw.synapse.AppliedSynapse;
import com.fiw.synapse.emitter.AnalogBounds;
import com.fiw.synapse.emitter.AnalogLevelEmitterMenu;
import com.fiw.synapse.emitter.AnalogLevelEmitterPart;
import com.fiw.synapse.emitter.EmitterContent;
import com.fiw.synapse.neoforge.Registers;

/** Registry entries of the Analog Level Emitter. */
public final class EmitterRegistration {
	private static final String NAME = "analog_level_emitter";

	public static void register() {
		EmitterContent.item = Registers.part(NAME, AnalogLevelEmitterPart.class, ModelledAnalogLevelEmitterPart::new)::get;
		EmitterContent.menu = Registers.MENUS.register(NAME, () -> AnalogLevelEmitterMenu.buildType(AppliedSynapse.id(NAME)));
		EmitterContent.exportedBounds = Registers.component("exported_analog_bounds", AnalogBounds.CODEC,
				AnalogBounds.STREAM_CODEC);
	}

	private EmitterRegistration() {
	}
}
