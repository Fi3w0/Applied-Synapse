package com.fiw.synapse.mixin;

import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import appeng.me.cluster.implementations.QuantumCluster;
import appeng.me.service.helpers.ConnectionWrapper;

/** The link a Quantum Bridge believes it has, which AE2 keeps to itself. Both ends share one wrapper. */
@Mixin(QuantumCluster.class)
public interface QuantumClusterAccessor {
	@Accessor("connection")
	@Nullable
	ConnectionWrapper applied_synapse$connection();
}
