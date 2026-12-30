package com.fiw.synapse.mixin.client;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.fiw.synapse.client.ring.RingSlotFrame;

import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.world.item.CreativeModeTab;

/**
 * The creative screen lays the inventory menu's slots out by index and would put the ring
 * slot on top of the hotbar; this moves it beside the armor.
 */
@Mixin(CreativeModeInventoryScreen.class)
public abstract class CreativeInventoryScreenMixin {
	@Inject(method = "selectTab", at = @At("TAIL"))
	private void synapse$placeRingSlot(CreativeModeTab tab, CallbackInfo callback) {
		RingSlotFrame.placeInCreative(((CreativeModeInventoryScreen) (Object) this).getMenu());
	}
}
