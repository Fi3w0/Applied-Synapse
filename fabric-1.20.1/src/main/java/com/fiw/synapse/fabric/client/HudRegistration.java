package com.fiw.synapse.fabric.client;

import org.lwjgl.glfw.GLFW;

import com.fiw.synapse.client.hud.CyberHud;
import com.fiw.synapse.client.hud.HudEvents;
import com.fiw.synapse.client.hud.HudSettings;
import com.fiw.synapse.client.ring.RingKeys;
import com.fiw.synapse.client.ring.RingView;
import com.fiw.synapse.fabric.ring.RingRegistration;
import com.mojang.blaze3d.platform.InputConstants;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.loader.api.FabricLoader;

import net.minecraft.client.KeyMapping;
import net.minecraft.client.gui.components.toasts.Toast;
import net.minecraft.client.gui.screens.Screen;

import appeng.client.gui.me.common.FinishedJobToast;

/** Client wiring of the HUD's keys and settings. The game's own HUD calls it through the mixins. */
public final class HudRegistration {
	private static final KeyMapping TOGGLE = new KeyMapping("key.applied_synapse.cyber_hud", GLFW.GLFW_KEY_H, RingKeys.CATEGORY);
	/** Fabric has no keys with Shift: Shift with the key above does the same as this one. */
	private static final KeyMapping PANELS = new KeyMapping("key.applied_synapse.hud_panels",
			InputConstants.UNKNOWN.getValue(), RingKeys.CATEGORY);

	static void register() {
		HudSettings.foodDetails = FabricLoader.getInstance().isModLoaded("appleskin");
		HudSettings.showAll = RingKeys.SHOW_ALL::isDown;
		RingRegistration.clientCraftDone = payload -> HudEvents.craftDone(payload.output());
		KeyBindingHelper.registerKeyBinding(TOGGLE);
		KeyBindingHelper.registerKeyBinding(PANELS);
		ClientTickEvents.END_CLIENT_TICK.register(client -> {
			while (TOGGLE.consumeClick()) {
				if (Screen.hasShiftDown() && PANELS.isUnbound()) {
					otherPanels();
				} else if (RingView.status().worn()) {
					// Without a ring there is nothing to see change.
					HudSettings.saveReplaceVanilla.accept(!HudSettings.current.get().replaceVanilla());
				}
			}
			while (PANELS.consumeClick()) {
				otherPanels();
			}
		});
	}

	private static void otherPanels() {
		if (RingView.status().worn()) {
			HudSettings.savePanels.accept(HudSettings.current.get().panels().other());
		}
	}

	/** Whether the visor stands in for the game's own crosshair, hotbar and bars now. */
	public static boolean replacesVanilla() {
		return CyberHud.replacesVanilla();
	}

	/** Whether our own popup stands in for this one. */
	public static boolean replacesToast(Toast toast) {
		return toast instanceof FinishedJobToast && HudEvents.replacesCraftToast();
	}

	private HudRegistration() {
	}
}
