package com.fiw.synapse.neoforge.client.ring;

import java.util.Set;

import org.lwjgl.glfw.GLFW;

import com.fiw.synapse.AppliedSynapse;
import com.fiw.synapse.client.hud.CyberHud;
import com.fiw.synapse.client.hud.HudEvents;
import com.fiw.synapse.client.hud.HudSettings;
import com.fiw.synapse.client.hud.RingHud;
import com.fiw.synapse.client.hud.draw.HudMesh;
import com.fiw.synapse.client.ring.RingKeys;
import com.fiw.synapse.client.ring.RingView;
import com.fiw.synapse.neoforge.ring.RingRegistration;

import com.mojang.blaze3d.platform.InputConstants;

import net.minecraft.client.KeyMapping;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.resources.Identifier;

import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.CustomizeGuiOverlayEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.event.RenderGuiLayerEvent;
import net.neoforged.neoforge.client.event.ToastAddEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;
import net.neoforged.neoforge.client.settings.KeyConflictContext;
import net.neoforged.neoforge.client.settings.KeyModifier;
import net.neoforged.neoforge.common.NeoForge;

import appeng.client.gui.me.common.FinishedJobToast;

/** Client wiring of the HUD: its layers, the vanilla layers it stands in for, and its keys. */
final class HudRegistration {
	private static final KeyMapping TOGGLE = new KeyMapping("key.applied_synapse.cyber_hud", KeyConflictContext.IN_GAME,
			InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_H, RingKeys.CATEGORY);
	private static final KeyMapping PANELS = new KeyMapping("key.applied_synapse.hud_panels", KeyConflictContext.IN_GAME,
			KeyModifier.SHIFT, InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_H, RingKeys.CATEGORY);
	/** The vanilla layers whose facts the visor shows itself. Everything else stays. */
	private static final Set<Identifier> REPLACED = Set.of(VanillaGuiLayers.CROSSHAIR, VanillaGuiLayers.HOTBAR,
			VanillaGuiLayers.PLAYER_HEALTH, VanillaGuiLayers.ARMOR_LEVEL, VanillaGuiLayers.FOOD_LEVEL,
			VanillaGuiLayers.VEHICLE_HEALTH, VanillaGuiLayers.AIR_LEVEL,
			VanillaGuiLayers.CONTEXTUAL_INFO_BAR_BACKGROUND, VanillaGuiLayers.EXPERIENCE_LEVEL,
			VanillaGuiLayers.CONTEXTUAL_INFO_BAR);

	/** Draws on vanilla's hunger and health bars, which are not there under the visor. */
	private static final String APPLE_SKIN = "appleskin";

	static void register(IEventBus modBus) {
		HudSettings.foodDetails = ModList.get().isLoaded(APPLE_SKIN);
		HudMesh.sink = GuiGraphicsExtractor::submitGuiElementRenderState;
		HudSettings.showAll = RingKeys.SHOW_ALL::isDown;
		RingRegistration.clientCraftDone = payload -> HudEvents.craftDone(payload.output());
		modBus.addListener(RegisterGuiLayersEvent.class, event -> {
			// Under the item name, effects and boss bars; the popups over them.
			event.registerAbove(VanillaGuiLayers.CONTEXTUAL_INFO_BAR, AppliedSynapse.id("cyber_hud"), CyberHud::render);
			event.registerBelow(VanillaGuiLayers.CHAT, AppliedSynapse.id("ring_hud"), RingHud::render);
		});
		modBus.addListener(RegisterKeyMappingsEvent.class, event -> {
			event.register(TOGGLE);
			event.register(PANELS);
		});
		var bus = NeoForge.EVENT_BUS;
		bus.addListener(ToastAddEvent.class, event -> {
			if (event.getToast() instanceof FinishedJobToast && HudEvents.replacesCraftToast()) {
				event.setCanceled(true);
			}
		});
		bus.addListener(EventPriority.HIGH, RenderGuiLayerEvent.Pre.class, event -> {
			if ((REPLACED.contains(event.getName()) || event.getName().getNamespace().equals(APPLE_SKIN)) && CyberHud.replacesVanilla()) {
				event.setCanceled(true);
			}
		});
		bus.addListener(EventPriority.LOWEST, CustomizeGuiOverlayEvent.BossEventProgress.class,
				event -> RingHud.belowBossBar(event.getY() + 7));
		bus.addListener(ClientTickEvent.Post.class, event -> {
			while (TOGGLE.consumeClick()) {
				// Without a ring there is nothing to see change.
				if (RingView.status().worn()) {
					HudSettings.saveReplaceVanilla.accept(!HudSettings.current.get().replaceVanilla());
				}
			}
			while (PANELS.consumeClick()) {
				if (RingView.status().worn()) {
					HudSettings.savePanels.accept(HudSettings.current.get().panels().other());
				}
			}
		});
	}

	private HudRegistration() {
	}
}
