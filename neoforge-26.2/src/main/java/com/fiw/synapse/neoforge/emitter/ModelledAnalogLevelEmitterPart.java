package com.fiw.synapse.neoforge.emitter;

import com.fiw.synapse.emitter.AnalogLevelEmitterPart;

import net.neoforged.neoforge.model.data.ModelData;

import appeng.api.parts.IPartItem;
import appeng.parts.automation.PartModelData;

/** Adds the lit state to the model data, so AE2's level emitter model shows on or off. */
final class ModelledAnalogLevelEmitterPart extends AnalogLevelEmitterPart {
	ModelledAnalogLevelEmitterPart(IPartItem<?> partItem) {
		super(partItem);
	}

	@Override
	public void collectModelData(ModelData.Builder builder) {
		super.collectModelData(builder);
		builder.with(PartModelData.LEVEL_EMITTER_ON, isLit());
	}
}
