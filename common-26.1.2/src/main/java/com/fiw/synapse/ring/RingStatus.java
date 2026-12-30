package com.fiw.synapse.ring;

import java.util.Locale;

import net.minecraft.network.chat.Component;

/** Why a worn ring does or does not work right now. */
public enum RingStatus {
	UNLINKED,
	NO_NETWORK,
	OUT_OF_RANGE,
	NO_POWER,
	ONLINE;

	public Component text() {
		return Component.translatable("ring.applied_synapse.status." + name().toLowerCase(Locale.ROOT));
	}

	/** What the player can do about it. */
	public Component tip() {
		return Component.translatable("gui.applied_synapse.ring.status_tip." + name().toLowerCase(Locale.ROOT));
	}
}
