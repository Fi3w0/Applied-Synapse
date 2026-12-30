package com.fiw.synapse.mixin.client;

import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.world.inventory.Slot;

/** Where an inventory screen lies, and the slot under the mouse. */
@Mixin(AbstractContainerScreen.class)
public interface ContainerScreenAccessor {
	@Accessor("leftPos")
	int synapse$left();

	@Accessor("topPos")
	int synapse$top();

	@Accessor("hoveredSlot")
	@Nullable
	Slot synapse$hoveredSlot();
}
