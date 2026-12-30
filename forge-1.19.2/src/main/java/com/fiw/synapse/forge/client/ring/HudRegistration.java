package com.fiw.synapse.forge.client.ring;

import java.util.Set;

import org.lwjgl.glfw.GLFW;

import com.fiw.synapse.AppliedSynapse;
import com.fiw.synapse.client.hud.CyberHud;
import com.fiw.synapse.client.hud.HudChat;
import com.fiw.synapse.client.hud.HudEvents;
import com.fiw.synapse.client.hud.HudSettings;
import com.fiw.synapse.client.hud.RingHud;
import com.fiw.synapse.client.hud.draw.HudMesh;
import com.fiw.synapse.client.ring.RingKeys;
import com.fiw.synapse.client.ring.RingView;
import com.fiw.synapse.forge.ring.RingRegistration;

import com.mojang.blaze3d.platform.InputConstants;

import com.fiw.synapse.client.compat.GuiGraphics;
import net.minecraft.client.KeyMapping;
import net.minecraft.resources.ResourceLocation;

import net.minecraftforge.client.event.CustomizeGuiOverlayEvent;
import net.minecraftforge.client.event.RegisterGuiOverlaysEvent;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.client.event.RenderGuiOverlayEvent;
import net.minecraftforge.client.event.ToastAddEvent;
import net.minecraftforge.client.gui.overlay.VanillaGuiOverlay;
import net.minecraftforge.client.settings.KeyConflictContext;
import net.minecraftforge.client.settings.KeyModifier;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.ModList;

import appeng.client.gui.me.common.FinishedJobToast;

/** Client wiring of the HUD: its layers, the vanilla layers it stands in for, and its keys. */
final class HudRegistration {
	private static final KeyMapping TOGGLE = new KeyMapping("key.applied_synapse.cyber_hud", KeyConflictContext.IN_GAME,
			InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_H, RingKeys.CATEGORY);
	private static final KeyMapping PANELS = new KeyMapping("key.applied_synapse.hud_panels", KeyConflictContext.IN_GAME,
			KeyModifier.SHIFT, InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_H, RingKeys.CATEGORY);
	/** The vanilla layers whose facts the visor shows itself. Everything else stays. */
	private static final Set<ResourceLocation> REPLACED = Set.of(VanillaGuiOverlay.CROSSHAIR.id(),
			VanillaGuiOverlay.HOTBAR.id(), VanillaGuiOverlay.PLAYER_HEALTH.id(), VanillaGuiOverlay.ARMOR_LEVEL.id(),
			VanillaGuiOverlay.FOOD_LEVEL.id(), VanillaGuiOverlay.MOUNT_HEALTH.id(), VanillaGuiOverlay.AIR_LEVEL.id(),
			VanillaGuiOverlay.JUMP_BAR.id(), VanillaGuiOverlay.EXPERIENCE_BAR.id());

	/** Draws on vanilla's hunger and health bars, which are not there under the visor. */
	private static final String APPLE_SKIN = "appleskin";

	static void register(IEventBus modBus) {
		HudSettings.foodDetails = ModList.get().isLoaded(APPLE_SKIN);
		HudSettings.showAll = RingKeys.SHOW_ALL::isDown;
		RingRegistration.clientCraftDone = payload -> HudEvents.craftDone(payload.output());
		modBus.addListener((RegisterGuiOverlaysEvent event) -> {
			// Under the item name, effects and boss bars; the popups over them.
			event.registerAbove(VanillaGuiOverlay.EXPERIENCE_BAR.id(), "cyber_hud",
					(gui, poses, partial, width, height) -> CyberHud.render(new GuiGraphics(poses), partial));
			event.registerBelow(VanillaGuiOverlay.CHAT_PANEL.id(), "ring_hud",
					(gui, poses, partial, width, height) -> RingHud.render(new GuiGraphics(poses), partial));
		});
		modBus.addListener((RegisterKeyMappingsEvent event) -> {
			event.register(TOGGLE);
			event.register(PANELS);
		});
		var bus = MinecraftForge.EVENT_BUS;
		bus.addListener((ToastAddEvent event) -> {
			if (event.getToast() instanceof FinishedJobToast && HudEvents.replacesCraftToast()) {
				event.setCanceled(true);
			}
		});
		bus.addListener(EventPriority.HIGH, (RenderGuiOverlayEvent.Pre event) -> {
			ResourceLocation id = event.getOverlay().id();
			if ((REPLACED.contains(id) || id.getNamespace().equals(APPLE_SKIN)) && CyberHud.replacesVanilla()) {
				event.setCanceled(true);
			}
		});
		bus.addListener(EventPriority.LOWEST, (CustomizeGuiOverlayEvent.Chat event) -> event.setPosY(event.getPosY() - HudChat.lift()));
		bus.addListener(EventPriority.LOWEST, (CustomizeGuiOverlayEvent.BossEventProgress event) -> RingHud.belowBossBar(event.getY() + 7));
		bus.addListener((TickEvent.ClientTickEvent event) -> {
			if (event.phase != TickEvent.Phase.END) {
				return;
			}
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
