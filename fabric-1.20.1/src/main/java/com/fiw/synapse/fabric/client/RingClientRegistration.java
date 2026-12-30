package com.fiw.synapse.fabric.client;

import com.fiw.synapse.AppliedSynapse;
import com.fiw.synapse.client.config.HudConfig;
import com.fiw.synapse.client.hud.RingHud;
import com.fiw.synapse.client.integration.NetworkMapView;
import com.fiw.synapse.client.integration.WorldBeacons;
import com.fiw.synapse.client.ring.RingHandLayer;
import com.fiw.synapse.client.ring.RingKeys;
import com.fiw.synapse.client.ring.RingSlotFrame;
import com.fiw.synapse.client.ring.RingView;
import com.fiw.synapse.fabric.ring.RingRegistration;

import fuzs.forgeconfigapiport.api.config.v2.ForgeConfigRegistry;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.rendering.v1.LivingEntityFeatureRendererRegistrationCallback;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;

import net.minecraft.client.renderer.entity.player.PlayerRenderer;

import net.minecraftforge.fml.config.ModConfig;

/** Client wiring of the ring: keys, inventory slot and hand model. The held arm comes from a mixin. */
final class RingClientRegistration {
	static void register() {
		ForgeConfigRegistry.INSTANCE.register(AppliedSynapse.MOD_ID, ModConfig.Type.CLIENT, HudConfig.define());
		HudRegistration.register();
		RingRegistration.clientStatus = RingView::receive;
		RingRegistration.clientAim = RingView::receive;
		RingRegistration.clientMap = NetworkMapView::receive;
		RingKeys.ALL.forEach(KeyBindingHelper::registerKeyBinding);
		LivingEntityFeatureRendererRegistrationCallback.EVENT.register((type, renderer, helper, context) -> {
			if (renderer instanceof PlayerRenderer player) {
				helper.register(new RingHandLayer(player));
			}
		});
		ClientTickEvents.END_CLIENT_TICK.register(RingKeys::tick);
		// Not on leaving: the game then throws away what waits to be run.
		ClientPlayConnectionEvents.JOIN.register((handler, sender, client) -> client.execute(() -> {
			RingView.clear();
			RingHud.clear();
		}));
		WorldRenderEvents.LAST.register(context -> WorldBeacons.render(context.matrixStack()));
		ScreenEvents.AFTER_INIT.register((client, screen, width, height) -> ScreenEvents.afterRender(screen)
				.register((shown, graphics, mouseX, mouseY, partial) -> RingSlotFrame.tooltip(shown, graphics, mouseX, mouseY)));
	}

	private RingClientRegistration() {
	}
}
