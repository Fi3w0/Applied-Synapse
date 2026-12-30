package com.fiw.synapse.fabric;

import com.fiw.synapse.farming.HarvestPlanePart;


import appeng.api.parts.IPartItem;

/** Adds the plane's edge connections to the model data, so neighbouring planes join up. */
final class ModelledHarvestPlanePart extends HarvestPlanePart {
	ModelledHarvestPlanePart(IPartItem<?> partItem) {
		super(partItem);
	}

	@Override
	public Object getRenderAttachmentData() {
		return getConnections();
	}
}
