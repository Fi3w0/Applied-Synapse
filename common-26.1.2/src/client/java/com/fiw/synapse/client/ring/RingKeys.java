package com.fiw.synapse.client.ring;

import java.util.List;

import org.lwjgl.glfw.GLFW;

import com.fiw.synapse.AppliedSynapse;
import com.fiw.synapse.core.ring.FreeName;
import com.fiw.synapse.ring.RingActionPayload;
import com.fiw.synapse.ring.RingActionPayload.Action;
import com.fiw.synapse.ring.Waypoint;

import com.mojang.blaze3d.platform.InputConstants;

import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.network.protocol.common.ServerboundCustomPayloadPacket;

/** The ring's keys. The loader registers them; {@link #tick} acts on them once per client tick. */
public final class RingKeys {
	public static final KeyMapping.Category CATEGORY = new KeyMapping.Category(AppliedSynapse.id("main"));
	// Defaults stay clear of vanilla (G is Quick Actions), GuideME and Curios (G), JourneyMap (J and B),
	// Iris (K, O and R), Advanced AE (Z) and Xaero's Minimap (B, U, Y and Z).
	public static final KeyMapping OPEN = key("open", GLFW.GLFW_KEY_N);
	public static final KeyMapping DEPOSIT = key("quick_deposit", GLFW.GLFW_KEY_I);
	/** Fills the hotbar as saved; while sneaking it saves the hotbar. */
	public static final KeyMapping LOADOUT = key("loadout", GLFW.GLFW_KEY_PERIOD);
	public static final KeyMapping MARK = key("team_mark", GLFW.GLFW_KEY_COMMA);
	public static final KeyMapping WAYPOINT = key("add_waypoint", InputConstants.UNKNOWN.getValue());
	public static final KeyMapping LOCKDOWN = key("lockdown", InputConstants.UNKNOWN.getValue());
	/** Held down: shows every part of the HUD. */
	public static final KeyMapping SHOW_ALL = key("show_hud", GLFW.GLFW_KEY_LEFT_ALT);
	public static final List<KeyMapping> ALL = List.of(OPEN, DEPOSIT, LOADOUT, MARK, SHOW_ALL, WAYPOINT, LOCKDOWN);

	private RingKeys() {
	}

	private static KeyMapping key(String name, int key) {
		return new KeyMapping("key.applied_synapse." + name, key, CATEGORY);
	}

	public static void tick(Minecraft minecraft) {
		if (minecraft.player == null || minecraft.getConnection() == null) {
			return;
		}
		while (OPEN.consumeClick()) {
			send(RingActionPayload.of(Action.OPEN_SCREEN));
		}
		while (DEPOSIT.consumeClick()) {
			send(RingActionPayload.of(Action.QUICK_DEPOSIT));
		}
		while (LOADOUT.consumeClick()) {
			send(RingActionPayload.of(minecraft.player.isShiftKeyDown() ? Action.LOADOUT_SAVE : Action.LOADOUT_REFILL));
		}
		while (MARK.consumeClick()) {
			send(RingActionPayload.of(Action.MARK));
		}
		while (WAYPOINT.consumeClick()) {
			saveWaypoint("");
		}
		while (LOCKDOWN.consumeClick()) {
			send(RingActionPayload.of(Action.LOCKDOWN));
		}
	}

	/** Saves the place the player stands on. Without a name it gets a numbered one. */
	static void saveWaypoint(String name) {
		var taken = RingView.status().waypoints().stream().map(Waypoint::name).toList();
		send(new RingActionPayload(Action.ADD_WAYPOINT, 0, !name.isBlank() ? name.strip()
				: FreeName.next(taken, number -> I18n.get("gui.applied_synapse.ring.waypoint_name", number))));
	}

	public static void send(RingActionPayload payload) {
		Minecraft.getInstance().getConnection().send(new ServerboundCustomPayloadPacket(payload));
	}
}
