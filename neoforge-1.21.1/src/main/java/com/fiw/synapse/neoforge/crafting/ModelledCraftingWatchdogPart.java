package com.fiw.synapse.neoforge.crafting;

import com.fiw.synapse.PartAppearance;
import appeng.api.parts.IPartModel;
import com.fiw.synapse.crafting.CraftingWatchdogPart;


import appeng.api.parts.IPartItem;

/** Adds the lit state to the model data, so the emitter model lights up while a job is stuck. */
final class ModelledCraftingWatchdogPart extends CraftingWatchdogPart {
	private static final PartAppearance OFF = PartAppearance.emitter("crafting_watchdog_off");
	private static final PartAppearance ON = PartAppearance.emitter("crafting_watchdog_on");

	@Override
	public IPartModel getStaticModels() {
		return (isStuck() ? ON : OFF).select(isPowered(), isActive());
	}

	ModelledCraftingWatchdogPart(IPartItem<?> partItem) {
		super(partItem);
	}

}
