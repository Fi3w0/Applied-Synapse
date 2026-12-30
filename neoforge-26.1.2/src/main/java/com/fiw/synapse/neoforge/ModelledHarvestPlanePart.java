package com.fiw.synapse.neoforge;

import com.fiw.synapse.farming.HarvestPlanePart;

import net.neoforged.neoforge.model.data.ModelData;

import appeng.api.parts.IPartItem;
import appeng.parts.automation.PartModelData;

/** Adds the plane's edge connections to the model data, so neighbouring planes join up. */
final class ModelledHarvestPlanePart extends HarvestPlanePart {
	ModelledHarvestPlanePart(IPartItem<?> partItem) {
		super(partItem);
	}

	@Override
	public void collectModelData(ModelData.Builder builder) {
		super.collectModelData(builder);
		builder.with(PartModelData.CONNECTIONS, getConnections());
	}
}
