package com.fiw.synapse.client.hud;

import org.jetbrains.annotations.Nullable;

import com.fiw.synapse.client.hud.draw.HudIcon;

import net.minecraft.network.chat.Component;

import appeng.api.stacks.AEKey;

/** One popup: an icon, or the thing it tells of, a short title and at most one more line. */
record HudNotice(HudIcon icon, Component title, @Nullable Component detail, int color, @Nullable AEKey what) {
	HudNotice(HudIcon icon, Component title, @Nullable Component detail, int color) {
		this(icon, title, detail, color, null);
	}
}
