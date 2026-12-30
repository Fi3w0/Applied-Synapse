package com.fiw.synapse.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import appeng.api.stacks.GenericStack;
import appeng.crafting.CraftingLink;
import appeng.crafting.execution.ExecutingCraftingJob;

/** The package-private fields of a running AE2 crafting job that the craft history needs. */
@Mixin(ExecutingCraftingJob.class)
public interface ExecutingCraftingJobAccessor {
	@Accessor("playerId")
	Integer applied_synapse$playerId();

	@Accessor("playerId")
	void applied_synapse$setPlayerId(Integer playerId);

	@Accessor("finalOutput")
	GenericStack applied_synapse$finalOutput();

	@Accessor("link")
	CraftingLink applied_synapse$link();
}
