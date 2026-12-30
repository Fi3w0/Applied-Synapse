package com.fiw.synapse.fabric.client;

import com.fiw.synapse.AppliedSynapse;
import com.fiw.synapse.client.compat.GuiGraphics;
import com.fiw.synapse.client.compat.Tooltips;
import com.fiw.synapse.client.config.HudConfig;
import com.fiw.synapse.client.hud.RingHud;
import com.fiw.synapse.client.integration.NetworkMapView;
import com.fiw.synapse.client.integration.WorldBeacons;
import com.fiw.synapse.client.ring.RingHandLayer;
import com.fiw.synapse.client.ring.RingKeys;
import com.fiw.synapse.client.ring.RingSlotFrame;
import com.fiw.synapse.client.ring.RingView;
import com.fiw.synapse.fabric.ring.RingRegistration;

import com.mojang.blaze3d.vertex.PoseStack;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.rendering.v1.LivingEntityFeatureRendererRegistrationCallback;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;

import net.minecraft.client.renderer.entity.player.PlayerRenderer;

import net.minecraftforge.api.ModLoadingContext;
import net.minecraftforge.fml.config.ModConfig;

/** Client wiring of the ring: keys, inventory slot and hand model. The held arm comes from a mixin. */
final class RingClientRegistration {
	static void register() {
		ModLoadingContext.registerConfig(AppliedSynapse.MOD_ID, ModConfig.Type.CLIENT, HudConfig.define());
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
		// The camera's turn is already set for the shaders at this point.
		WorldRenderEvents.LAST.register(context -> WorldBeacons.render(new PoseStack()));
		ScreenEvents.AFTER_INIT.register((client, screen, width, height) -> ScreenEvents.afterRender(screen)
				.register((shown, pose, mouseX, mouseY, partial) -> {
					RingSlotFrame.tooltip(shown, new GuiGraphics(pose), mouseX, mouseY);
					Tooltips.render(shown, pose, mouseX, mouseY);
				}));
	}

	private RingClientRegistration() {
	}
}
