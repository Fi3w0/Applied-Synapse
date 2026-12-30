package com.fiw.synapse.tooltip;

import java.util.Locale;

import com.fiw.synapse.core.ElapsedTime;

import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

/** How long something has lasted, in the player's language: "20m 34s" rather than 1234 seconds. */
public final class TimeText {
	private static final String KEY = "time.applied_synapse.";

	private TimeText() {
	}

	public static MutableComponent ofSeconds(long seconds) {
		ElapsedTime time = ElapsedTime.ofSeconds(seconds);
		String key = KEY + time.unit().name().toLowerCase(Locale.ROOT);
		return time.small() == 0 ? Component.translatable(key, time.big())
				: Component.translatable(key + "_and", time.big(), time.small());
	}

	public static MutableComponent ofTicks(long ticks) {
		return ofSeconds(ticks / 20);
	}
}
