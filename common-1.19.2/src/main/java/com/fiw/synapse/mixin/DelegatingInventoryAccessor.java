package com.fiw.synapse.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

import appeng.api.storage.MEStorage;
import appeng.me.storage.DelegatingMEInventory;

@Mixin(value = DelegatingMEInventory.class, remap = false)
public interface DelegatingInventoryAccessor {
	@Invoker("getDelegate")
	MEStorage synapse$delegate();
}
