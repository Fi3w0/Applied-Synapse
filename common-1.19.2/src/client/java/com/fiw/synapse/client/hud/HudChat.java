package com.fiw.synapse.client.hud;

import net.minecraft.client.Minecraft;

/** Raises the chat over the visor's pane in the lower left corner. */
public final class HudChat {
	/** Vanilla's gap below the chat. */
	private static final int BOTTOM = 40;

	private HudChat() {
	}

	/** How much higher than vanilla's the lowest line of the chat sits. */
	public static int lift() {
		return Math.max(0, HudRoom.floor() - BOTTOM);
	}

	/** The height the chat may use, from the one set in the options, so its top stays on the screen. */
	public static int height(int wanted) {
		int lift = lift();
		if (lift == 0) {
			return wanted;
		}
		return Math.min(wanted, Math.max(40, Minecraft.getInstance().getWindow().getGuiScaledHeight() - BOTTOM - lift));
	}
}
