package com.fiw.synapse.mixin.client;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.fiw.synapse.client.ring.RingSlotFrame;

import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;

/**
 * The creative screen lays the inventory menu's slots out by index and would put the ring
 * slot on top of the hotbar; this moves it beside the armor before its slot widgets are built.
 */
@Mixin(CreativeModeInventoryScreen.class)
public abstract class CreativeInventoryScreenMixin {
	@Inject(method = "updateSlotWidgets", at = @At("HEAD"))
	private void synapse$placeRingSlot(CallbackInfo callback) {
		RingSlotFrame.placeInCreative(((CreativeModeInventoryScreen) (Object) this).getMenu());
	}
}
