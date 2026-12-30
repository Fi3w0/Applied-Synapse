package com.fiw.synapse.neoforge.clienttest.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import net.minecraft.client.MouseHandler;

/** Puts the game's own mouse where a check wants it, in window pixels. */
@Mixin(MouseHandler.class)
public interface MouseHandlerAccessor {
	@Accessor("xpos")
	void synapse$xpos(double x);

	@Accessor("ypos")
	void synapse$ypos(double y);
}
