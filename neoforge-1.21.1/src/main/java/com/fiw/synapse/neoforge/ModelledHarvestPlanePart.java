package com.fiw.synapse.neoforge;

import com.fiw.synapse.farming.HarvestPlanePart;

import net.neoforged.neoforge.client.model.data.ModelData;

import appeng.api.parts.IPartItem;
import appeng.parts.automation.PlaneModelData;

/** Adds the plane's edge connections to the model data, so neighbouring planes join up. */
final class ModelledHarvestPlanePart extends HarvestPlanePart {
	ModelledHarvestPlanePart(IPartItem<?> partItem) {
		super(partItem);
	}

	@Override
	public ModelData getModelData() {
		return ModelData.builder().with(PlaneModelData.CONNECTIONS, getConnections()).build();
	}
}
