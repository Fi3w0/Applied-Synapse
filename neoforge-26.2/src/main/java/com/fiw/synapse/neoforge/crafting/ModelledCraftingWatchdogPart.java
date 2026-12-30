package com.fiw.synapse.neoforge.crafting;

import com.fiw.synapse.crafting.CraftingWatchdogPart;

import net.neoforged.neoforge.model.data.ModelData;

import appeng.api.parts.IPartItem;
import appeng.parts.automation.PartModelData;

/** Adds the lit state to the model data, so the emitter model lights up while a job is stuck. */
final class ModelledCraftingWatchdogPart extends CraftingWatchdogPart {
	ModelledCraftingWatchdogPart(IPartItem<?> partItem) {
		super(partItem);
	}

	@Override
	public void collectModelData(ModelData.Builder builder) {
		super.collectModelData(builder);
		builder.with(PartModelData.LEVEL_EMITTER_ON, isStuck());
	}
}
