package com.fiw.synapse.clienttest.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;

/** Forge has methods for these, Fabric does not. */
@Mixin(AbstractContainerScreen.class)
public interface PanelAccess {
	@Accessor("leftPos")
	int synapse$left();

	@Accessor("topPos")
	int synapse$top();

	@Accessor("imageWidth")
	int synapse$width();

	@Accessor("imageHeight")
	int synapse$height();
}
