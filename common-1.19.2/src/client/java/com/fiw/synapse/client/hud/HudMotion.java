package com.fiw.synapse.client.hud;

import java.util.HashMap;
import java.util.Map;

import net.minecraft.client.player.LocalPlayer;
import net.minecraft.Util;
import net.minecraft.world.item.ItemStack;

/** What makes the visor open and close: values that glide to their target, and what changed a moment ago. */
final class HudMotion {
	/** How long a part stays open after a change, in milliseconds. */
	private static final long RECENT = 2500;
	private static final float SPEED = 9;
	private static final Map<String, Float> VALUES = new HashMap<>();

	private static boolean open;
	private static long lastFrame;
	private static float step;
	private static long vitalsChanged;
	private static long foodChanged;
	private static long barChanged;
	private static float vitals;
	private static int food;
	private static int slot;
	private static float experience;

	private HudMotion() {
	}

	/** Once per frame, before anything is drawn. */
	static void update(LocalPlayer player) {
		long now = Util.getMillis();
		step = com.fiw.synapse.Numbers.clamp((now - lastFrame) / 1000F, 0, 0.1F);
		lastFrame = now;
		float nowVitals = player.getHealth() + player.getAbsorptionAmount() + 100 * player.getArmorValue();
		int nowFood = player.getFoodData().getFoodLevel();
		int nowSlot = player.getInventory().selected;
		float nowExperience = player.experienceLevel + player.experienceProgress;
		if (!open || nowVitals != vitals) {
			vitalsChanged = now;
		}
		// Hunger sinks all the time; only a meal or a low bar is news.
		if (!open || nowFood > food) {
			foodChanged = now;
		}
		if (!open || nowSlot != slot || nowExperience != experience || pickedUp(player) || player.getJumpRidingScale() > 0) {
			barChanged = now;
		}
		open = true;
		vitals = nowVitals;
		food = nowFood;
		slot = nowSlot;
		experience = nowExperience;
	}

	private static boolean pickedUp(LocalPlayer player) {
		for (int i = 0; i < 9; i++) {
			ItemStack stack = player.getInventory().getItem(i);
			if (stack.getPopTime() > 0) {
				return true;
			}
		}
		return false;
	}

	/** The visor is gone; when it is back it opens again from nothing. */
	static void close() {
		open = false;
		VALUES.clear();
	}

	static boolean vitalsRecent() {
		return Util.getMillis() - vitalsChanged < RECENT;
	}

	static boolean foodRecent() {
		return Util.getMillis() - foodChanged < RECENT;
	}

	static boolean barRecent() {
		return Util.getMillis() - barChanged < RECENT;
	}

	/** Moves the named value towards its target. Call it once per frame and name. */
	static float ease(String name, float target) {
		float from = VALUES.getOrDefault(name, 0F);
		float next = from + (target - from) * (1 - (float) Math.exp(-SPEED * step));
		if (Math.abs(target - next) < 0.002F) {
			next = target;
		}
		VALUES.put(name, next);
		return next;
	}

	static float ease(String name, boolean on) {
		return ease(name, on ? 1 : 0);
	}

	/** Where the named value is now. */
	static float value(String name) {
		return VALUES.getOrDefault(name, 0F);
	}

	/** Starts the named value over. */
	static void reset(String name) {
		VALUES.remove(name);
	}

	/** Seconds that wrap around now and then, for steady waves and turns. */
	static float time() {
		return Util.getMillis() % 3_600_000 / 1000F;
	}
}
