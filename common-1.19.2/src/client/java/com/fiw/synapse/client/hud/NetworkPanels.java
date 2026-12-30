package com.fiw.synapse.client.hud;

import java.util.List;

import org.jetbrains.annotations.Nullable;

import com.fiw.synapse.client.hud.Supplies.Supply;
import com.fiw.synapse.client.hud.draw.HudCanvas;
import com.fiw.synapse.client.hud.draw.HudIcon;
import com.fiw.synapse.client.hud.draw.HudMesh;
import com.fiw.synapse.client.hud.draw.HudPath;
import com.fiw.synapse.ring.RingStatus;
import com.fiw.synapse.ring.RingStatusPayload;

import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;

/**
 * The ring's numbers and notices, in one of two places: on two panes in the upper corners, or on
 * strips over the health and food panes with the notice under the compass. All of it hides until
 * something changes or the player asks for it.
 */
final class NetworkPanels {
	private static final float SLOPE = 0.1F;
	private static final int EDGE = 14;
	private static final int PANE = 92;
	private static final int PANE_HEIGHT = 34;
	private static final int UNDER_COMPASS = 40;
	private static final int WIDEST_NOTICE = 158;
	private static final int SUPPLY = 78;
	private static final int STRIP = 94;
	/** From the top of a strip to the top of the pane under it. */
	static final int STRIP_HEIGHT = 17;
	/** Middle and lower edge of the notice under the compass. */
	private static final int NOTICE_LINE = 32;
	private static final int NOTICE_EDGE = NOTICE_LINE + 10;

	private final HudCanvas canvas;
	private final RingStatusPayload status;
	private final List<Supply> supplies;
	@Nullable
	private final HudNotice notice;
	/** How far everything, the notice and the changed supplies are open. */
	private final float all;
	private final float noticed;
	private final float changed;
	/** Lower edge of the notice under the compass, once it is drawn. */
	int noticeEdge;
	/** Where the compass starts, and the lower edge of the boss bars. */
	private final int top;
	private final int bossBars;

	/** The last notice is still needed while it closes. */
	@Nullable
	private static HudNotice shown;

	/** Clears the retained notice on world exit. */
	static void clear() {
		shown = null;
	}

	NetworkPanels(HudCanvas canvas, RingStatusPayload status, @Nullable HudNotice notice, int top,
			int bossBars) {
		this.canvas = canvas;
		this.status = status;
		this.top = top;
		this.bossBars = bossBars;
		supplies = Supplies.of(status);
		if (notice != null) {
			shown = notice;
		}
		this.notice = shown;
		noticed = HudMotion.ease("notice", notice != null);
		all = HudMotion.ease("all", HudSettings.showAll.getAsBoolean());
		changed = HudMotion.ease("supplies", supplies.stream().anyMatch(Supply::dropped));
	}

	private Component status() {
		return status.lockdown() ? Component.translatable("hud.applied_synapse.lockdown") : status.status().text();
	}

	private boolean online() {
		return status.status() == RingStatus.ONLINE;
	}

	private double energy() {
		return status.creative() || status.maxEnergy() <= 0 ? 1
				: com.fiw.synapse.Numbers.clamp(status.energy() / status.maxEnergy(), 0, 1);
	}

	private int energyColor() {
		double energy = energy();
		return energy < 0.05 ? HudPalette.PINK : energy < 0.15 ? HudPalette.AMBER : HudPalette.HOLO;
	}

	private void ring(float x, float y, float size) {
		canvas.icon(HudIcon.RING, x, y);
		int color = energyColor() == HudPalette.HOLO ? HudPalette.ICE : energyColor();
		canvas.left(Math.round(energy() * 100) + "%", x + (size < 1 ? 7 : 7.6F), y - 3.4F * size, size, color);
	}

	private void cells(float x, float y, float size, float room) {
		var network = status.network();
		boolean full = network.cells() > 0 && network.fullCells() == network.cells();
		canvas.icon(HudIcon.CELL, x, y);
		count(network.fullCells(), network.cells(), x, y, size, room, full ? HudPalette.WARN : HudPalette.ICE);
	}

	private void cpus(float x, float y, float size, float room) {
		var network = status.network();
		canvas.icon(HudIcon.CPU, x, y);
		count(network.busyCpus(), network.cpus(), x, y, size, room,
				network.busyCpus() > 0 ? HudPalette.LILA : HudPalette.ICE);
	}

	private void count(int part, int whole, float x, float y, float size, float room, int color) {
		canvas.fit(HudCanvas.label(part + "/" + whole), x + (size < 1 ? 7 : 7.6F), y - 3.4F * size, room, size, color);
	}

	/** What is wrong with the link or the network, or nothing. */
	private boolean trouble(float x, float y, float size, float room) {
		HudIcon icon;
		Component text;
		int color;
		if (!online()) {
			icon = HudIcon.LINK;
			text = status();
			color = HudPalette.ROSE;
		} else if (status.lockdown()) {
			icon = HudIcon.LOCK;
			text = status();
			color = HudPalette.ROSE;
		} else if (status.network() != null && status.network().problems() > 0) {
			icon = HudIcon.PROBLEM;
			text = HudCanvas.label(Integer.toString(status.network().problems()));
			color = HudPalette.WARN;
		} else {
			return false;
		}
		canvas.icon(icon, x, y);
		canvas.fit(text, x + 7.6F, y - 3.4F * size, room, size, color);
		return true;
	}

	/** Two leaning panes in the upper corners. */
	void corners(LocalPlayer player, float compassHalf) {
		float middle = canvas.width / 2F;
		float wide = PANE;
		if (notice != null) {
			wide = Math.min(WIDEST_NOTICE, Math.max(PANE, 28 + noticeWidth()));
		}
		float width = PANE + (wide - PANE) * noticed;
		float y = 18;
		// Under the boss bars, or under the compass, where a small window has no room beside them.
		if (bossBars > 0 && EDGE + width > middle - 95) {
			y += bossBars;
		}
		float down = y - 18;
		if (EDGE + width > middle - compassHalf) {
			y = Math.max(y, y + (top + UNDER_COMPASS - y) * noticed);
		}
		y = HudRoom.underMinimap(EDGE, width, y, PANE_HEIGHT);
		float left = Math.max(all, noticed);
		Glass.pane(canvas, EDGE, y, width, PANE_HEIGHT, -SLOPE, left, () -> {
			canvas.fade(all * (1 - noticed), this::network);
			canvas.fade(noticed, () -> notice(11, 15, 21, width - 27));
		});
		int calm = online() && !status.lockdown() ? energyColor() : HudPalette.PINK;
		if (calm == HudPalette.HOLO && status.network() != null && status.network().problems() > 0) {
			calm = HudPalette.AMBER;
		}
		Glass.line(canvas, EDGE, y, 56, -SLOPE, (float) energy(), calm, 1 - left);
		if (!supplies.isEmpty()) {
			supplies(player, down, compassHalf);
		}
	}

	private void network() {
		ring(11, 9, 1);
		canvas.rect(6, 29.5F, 80, 2, HudMesh.fade(HudPalette.BACK, 0.5F));
		canvas.rect(6, 29.5F, (float) (80 * energy()), 2, HudMesh.fade(energyColor(), 0.95F));
		boolean trouble = trouble(11, 21.5F, 1, status.network() == null ? 66 : 26);
		if (status.network() != null) {
			cells(58, 9, 1, 24);
			cpus(58, 21.5F, 1, 24);
		} else if (!trouble) {
			canvas.fit(status(), 6, 18, 80, 1, HudPalette.ICE);
		}
	}

	private void supplies(LocalPlayer player, float down, float compassHalf) {
		float open = Math.max(all, changed);
		float corner = canvas.width - EDGE - SUPPLY;
		float beside = 9 + Math.max(down, HudRoom.effects(player, canvas.width) - 6);
		boolean tall = supplies.size() > 2;
		float x = HudRoom.besideSidebar(corner, SUPPLY, beside, beside + (tall ? 34 : 22) + SUPPLY * SLOPE);
		// Moved aside it would lie on the compass.
		float y = x < corner && x < canvas.width / 2F + compassHalf ? Math.max(beside, top + UNDER_COMPASS) : beside;
		y = HudRoom.underMinimap(x, SUPPLY, y, tall ? 34 : 22);
		Glass.pane(canvas, x, y, SUPPLY, 22 + (tall ? 12 * all : 0), SLOPE, open, () -> {
			int news = 0;
			for (int i = 0; i < supplies.size(); i++) {
				Supply supply = supplies.get(i);
				float restX = i % 2 == 0 ? 11 : 49;
				float restY = tall ? 9 + 15 * (i / 2) : 11;
				if (supply.dropped() && news < 2) {
					// Alone on the pane it stands at the outer end, where the eye finds it.
					float newsX = news++ == 0 ? 49 : 11;
					canvas.fade(1, () -> supply.draw(canvas, newsX + (restX - newsX) * all, 11 + (restY - 11) * all, 1,
							HudPalette.ICE));
				} else {
					canvas.fade(all, () -> supply.draw(canvas, restX, restY, 1, HudPalette.ICE));
				}
			}
		});
		boolean out = supplies.stream().anyMatch(supply -> supply.count() == 0);
		Glass.line(canvas, x + SUPPLY - 56, y + 3, 56, SLOPE, 1, out ? HudPalette.WARN : HudPalette.STEEL, 1 - open);
	}

	/** Strips over the health and food panes, and the notice under the compass. */
	void bottom(LocalPlayer player) {
		float y = canvas.height - VitalPanes.top(canvas.width) - STRIP_HEIGHT;
		boolean online = status.network() != null && online();
		boolean hasProblems = online && !status.lockdown() && status.network().problems() > 0;
		float width = hasProblems ? STRIP + 24 : STRIP;
		Glass.pane(canvas, 16, y, width, 14, 0.12F, all, () -> {
			ring(8, 7, 0.667F);
			if (!online || status.lockdown()) {
				if (!trouble(38, 7, 0.8F, 46)) {
					canvas.fit(status(), 36, 4.2F, 54, 0.8F, HudPalette.ICE);
				}
				return;
			}
			cells(42, 7, 0.667F, 14);
			cpus(71, 7, 0.667F, 15);
			if (hasProblems) {
				trouble(96, 7, 0.667F, 18);
			}
		});
		if (!supplies.isEmpty()) {
			float step = supplies.size() > 3 ? 23.4F : 32.5F;
			float size = supplies.size() > 3 ? 0.667F : 0.8F;
			float right = HudRoom.besideSidebar(canvas.width - 16 - STRIP, STRIP, y, y + 14 + STRIP * 0.12F);
			Glass.pane(canvas, right, y + STRIP * 0.12F, STRIP, 14, -0.12F, Math.max(all, changed),
					() -> {
						for (int i = 0; i < supplies.size(); i++) {
							Supply supply = supplies.get(i);
							float x = 8.5F + step * i;
							canvas.fade(supply.dropped() ? 1 : all, () -> supply.draw(canvas, x, 7, size, HudPalette.ICE));
						}
					});
		}
		canvas.fade(noticed, () -> noticeLine(player));
	}

	private float noticeWidth() {
		float detail = notice.detail() == null ? 0 : canvas.width(notice.detail(), 1);
		return Math.max(canvas.width(notice.title(), 1), detail);
	}

	/** Icon with one or two lines beside it. */
	private void notice(float iconX, float middle, float textX, float room) {
		if (notice == null) {
			return;
		}
		picture(iconX, middle);
		if (notice.detail() == null) {
			canvas.fit(notice.title(), textX, middle - 3.5F, room, 1, notice.color());
		} else {
			canvas.fit(notice.title(), textX, middle - 10, room, 1, notice.color());
			canvas.fit(notice.detail(), textX, middle + 1, room, 1, HudPalette.ICE);
		}
	}

	private void picture(float x, float y) {
		if (notice.what() == null) {
			canvas.icon(notice.icon(), x, y);
		} else {
			canvas.key(notice.what(), x, y);
		}
	}

	/** The notice on one line in the middle, on a soft shade. */
	private void noticeLine(LocalPlayer player) {
		if (notice == null) {
			return;
		}
		float room = canvas.width - 40;
		float title = Math.min(room * 0.55F, canvas.width(notice.title(), 1));
		float detail = notice.detail() == null ? 0 : Math.min(room - title - 24, canvas.width(notice.detail(), 1));
		float width = 14 + title + (detail > 0 ? 6 + detail : 0);
		float x = (canvas.width - width) / 2;
		// Bad effects are as high as this line, and a wide notice reaches further than the compass.
		int effects = HudRoom.effects(player, x + width);
		float y = Math.max(top + NOTICE_LINE, effects == 0 ? 0 : effects + NOTICE_EDGE - NOTICE_LINE);
		noticeEdge = Math.round(y) + NOTICE_EDGE - NOTICE_LINE;
		HudPath path = HudPath.line(x - 14, y, x + width / 3, y, x + width * 2 / 3, y, x + width + 14, y);
		canvas.mesh().shade(path, t -> 20, t -> HudMesh.fade(HudPalette.BACK, t == 0 || t == 1 ? 0 : 0.5F));
		picture(notice.what() == null ? x + 5 : x + 2, y);
		canvas.fit(notice.title(), x + 14, y - 3.5F, title + 0.5F, 1, notice.color());
		if (detail > 0) {
			canvas.fit(notice.detail(), x + 20 + title, y - 3.5F, detail + 0.5F, 1, HudPalette.ICE);
		}
	}
}
