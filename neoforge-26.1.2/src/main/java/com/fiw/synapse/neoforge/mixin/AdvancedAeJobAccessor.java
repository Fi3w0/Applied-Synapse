package com.fiw.synapse.neoforge.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import net.pedroksl.advanced_ae.common.logic.ExecutingCraftingJob;

import appeng.api.stacks.GenericStack;
import appeng.crafting.CraftingLink;

/** The package-private fields of a job in a Quantum Computer that the craft history needs. */
@Mixin(value = ExecutingCraftingJob.class, remap = false)
public interface AdvancedAeJobAccessor {
	@Accessor("playerId")
	Integer applied_synapse$playerId();

	@Accessor("finalOutput")
	GenericStack applied_synapse$finalOutput();

	@Accessor("link")
	CraftingLink applied_synapse$link();
}
