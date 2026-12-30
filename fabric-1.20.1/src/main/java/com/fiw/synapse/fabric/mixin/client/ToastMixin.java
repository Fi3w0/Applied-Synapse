package com.fiw.synapse.fabric.mixin.client;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.fiw.synapse.fabric.client.HudRegistration;

import net.minecraft.client.gui.components.toasts.Toast;
import net.minecraft.client.gui.components.toasts.ToastComponent;

/** AE2's popup for a finished craft stays away while the HUD shows its own. */
@Mixin(ToastComponent.class)
abstract class ToastMixin {
	@Inject(method = "addToast", at = @At("HEAD"), cancellable = true)
	private void synapse$own(Toast toast, CallbackInfo call) {
		if (HudRegistration.replacesToast(toast)) {
			call.cancel();
		}
	}
}
