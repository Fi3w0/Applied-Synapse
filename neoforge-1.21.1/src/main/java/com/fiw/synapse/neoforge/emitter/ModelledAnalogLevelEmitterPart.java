package com.fiw.synapse.neoforge.emitter;

import com.fiw.synapse.PartAppearance;
import appeng.api.parts.IPartModel;
import com.fiw.synapse.emitter.AnalogLevelEmitterPart;


import appeng.api.parts.IPartItem;

/** Adds the lit state to the model data, so AE2's level emitter model shows on or off. */
final class ModelledAnalogLevelEmitterPart extends AnalogLevelEmitterPart {
	private static final PartAppearance OFF = PartAppearance.emitter("analog_level_emitter_off");
	private static final PartAppearance ON = PartAppearance.emitter("analog_level_emitter_on");

	@Override
	public IPartModel getStaticModels() {
		return (isLit() ? ON : OFF).select(isPowered(), isActive());
	}

	ModelledAnalogLevelEmitterPart(IPartItem<?> partItem) {
		super(partItem);
	}

}
