package com.fiw.synapse.client.hud;

import java.util.function.Supplier;

import org.jetbrains.annotations.Nullable;

import com.fiw.synapse.client.ring.RingView;

import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.Player;

/** Keeps what Minecraft writes over the world and the HUD's panes clear of each other. */
public final class HudRoom {
	private static final int GAP = 3;
	private static final int LINE = 9;
	/** From one effect icon to the next, and from the top to below a row of them. */
	private static final int EFFECT = 25;
	private static final int EFFECT_ROW = 26;
	/** Lower edge of vanilla's lowest subtitle, above the lower edge of the screen. */
	private static final int SUBTITLES = 30;
	/** A line of text that minimaps write under the map, and a gap. */
	private static final int MAP_TEXT = 14;

	/** Where another mod's minimap is on the screen. */
	public record Box(int left, int top, int right, int bottom) {
	}

	/** Set by a map mod's adapter. Gives null while no minimap is shown. */
	public static Supplier<@Nullable Box> minimap = () -> null;

	/** The scoreboard at the right as this frame drew it; {@code sidebarBottom} is 0 without one. */
	private static int sidebarLeft;
	private static int sidebarTop;
	private static int sidebarBottom;

	private HudRoom() {
	}

	/** How high the HUD reaches in the lower corners, with a gap, or 0 when nothing of it is there. */
	static int floor() {
		Minecraft minecraft = Minecraft.getInstance();
		if (minecraft.player == null || minecraft.gui.hud.isHidden() || !RingView.status().worn()
				|| !CyberHud.isPlayerView(minecraft)) {
			return 0;
		}
		int top = VitalPanes.top(minecraft.getWindow().getGuiScaledWidth()) + GAP;
		if (HudSettings.current.get().panels() == HudSettings.Panels.BOTTOM) {
			return top + NetworkPanels.STRIP_HEIGHT;
		}
		return CyberHud.replacesVanilla() && minecraft.gameMode.canHurtPlayer() ? top : 0;
	}

	/** How much higher than vanilla's the subtitles stand. */
	public static int subtitleLift() {
		return Math.max(0, floor() - SUBTITLES);
	}

	/** How far above the lower edge of the screen the item name over the hotbar has to start, or 0 for vanilla's place. */
	public static int itemName(int width) {
		int floor = fits(width) ? 0 : floor();
		return floor == 0 ? 0 : floor + LINE;
	}

	/** The same for the middle of the message over it, which leaves room for the item name. */
	public static int message(int width) {
		int floor = fits(width) ? 0 : floor();
		return floor == 0 ? 0 : floor + LINE + LINE / 2 + 1;
	}

	/** Whether a centred text has room between the panes. */
	private static boolean fits(int width) {
		return width / 2 + GAP <= Minecraft.getInstance().getWindow().getGuiScaledWidth() / 2 - VitalPanes.INNER_EDGE;
	}

	/**
	 * Lower edge of the potion effects, which vanilla draws from the upper right corner inwards: good ones in the
	 * first row, bad ones in the second. 0 when no row reaches in as far as {@code right}.
	 */
	static int effects(Player player, float right) {
		int good = 0;
		int bad = 0;
		for (var effect : player.getActiveEffects()) {
			if (effect.showIcon()) {
				if (effect.getEffect().value().isBeneficial()) {
					good++;
				} else {
					bad++;
				}
			}
		}
		float room = Minecraft.getInstance().getWindow().getGuiScaledWidth() - right;
		return bad * EFFECT > room ? 2 * EFFECT_ROW : good * EFFECT > room ? EFFECT_ROW : 0;
	}

	/** Called for each part of the scoreboard that is drawn. */
	public static void sidebar(int left, int top, int bottom) {
		sidebarTop = sidebarBottom == 0 ? top : Math.min(sidebarTop, top);
		sidebarBottom = Math.max(sidebarBottom, bottom);
		sidebarLeft = left;
	}

	/** Once the frame is drawn: the scoreboard may be gone in the next one. */
	static void clear() {
		sidebarBottom = 0;
	}

	/** The top for a pane in an upper corner: {@code y}, or under the minimap where that is in the way. */
	public static float underMinimap(float x, float width, float y, float height) {
		Box map = minimap.get();
		return map != null && x < map.right() + GAP && x + width > map.left() - GAP && y < map.bottom() + MAP_TEXT
				&& y + height > map.top() ? map.bottom() + MAP_TEXT : y;
	}

	/** The left edge for a pane in a right corner: {@code x}, or beside the scoreboard where that is in the way. */
	static float besideSidebar(float x, float width, float top, float bottom) {
		return sidebarBottom > top && sidebarTop < bottom ? Math.min(x, sidebarLeft - GAP - width) : x;
	}
}
