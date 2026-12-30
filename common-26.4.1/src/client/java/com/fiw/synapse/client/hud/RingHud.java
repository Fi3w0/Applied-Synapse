package com.fiw.synapse.client.hud;

import java.util.ArrayList;
import java.util.List;

import org.jetbrains.annotations.Nullable;

import com.fiw.synapse.client.hud.draw.HudCanvas;
import com.fiw.synapse.client.hud.draw.HudIcon;
import com.fiw.synapse.client.hud.draw.HudMesh;
import com.fiw.synapse.client.integration.NetworkMapView;
import com.fiw.synapse.client.ring.RingView;
import com.fiw.synapse.core.integration.IntrusionAlert;
import com.fiw.synapse.integration.NetworkMapPayload;
import com.fiw.synapse.ring.RingCard;
import com.fiw.synapse.ring.RingStatus;
import com.fiw.synapse.ring.RingStatusPayload;
import com.fiw.synapse.ring.Waypoint;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Util;

/**
 * What the ring tells its wearer: the compass and the numbers of the ME HUD card, the notices,
 * and the start-up message. Hidden with F1.
 */
public final class RingHud {
	/** Half the width of the notice under the compass. */
	private static final int NOTICE_HALF = 120;
	private static final HudMesh MESH = new HudMesh();
	private static int bossBars;
	/** Lower edge and half width of what the last frame drew at the top, in screen units. */
	private static int drawnEdge;
	private static float drawnHalf;

	private RingHud() {
	}

	/** Called by the loader for each boss bar of this frame, with its lower edge. */
	public static void belowBossBar(int bottom) {
		bossBars = Math.max(bossBars, bottom);
	}

	/**
	 * How far down the compass and the notice reach over this stretch of the screen, or 0 where they
	 * are not. For other mods' boxes that want to stay clear of them.
	 */
	public static int lowerEdge(float left, float right) {
		float middle = Minecraft.getInstance().getWindow().getGuiScaledWidth() / 2F;
		return left < middle + drawnHalf && right > middle - drawnHalf ? drawnEdge : 0;
	}

	/** Resets retained HUD state on world exit so notices and counters never leak across worlds. */
	public static void clear() {
		bossBars = 0;
		drawnEdge = 0;
		drawnHalf = 0;
		HudRoom.clear();
		HudEvents.reset();
		NetworkPanels.clear();
		Supplies.clear();
		HudMotion.close();
	}

	public static void render(GuiGraphicsExtractor graphics) {
		DeltaTracker delta = graphics.deltaTracker();
		Minecraft minecraft = Minecraft.getInstance();
		int top = bossBars;
		bossBars = 0;
		drawnEdge = 0;
		draw(graphics, delta, minecraft, top);
		HudRoom.clear();
	}

	private static void draw(GuiGraphicsExtractor graphics, DeltaTracker delta, Minecraft minecraft, int bossBars) {
		if (minecraft.player == null) {
			return;
		}
		RingStatusPayload status = RingView.status();
		HudEvents.update(minecraft.player, status);
		if (minecraft.gui.hud.isHidden() || !status.worn() || !CyberHud.isPlayerView(minecraft)) {
			return;
		}
		int top = bossBars;
		HudSettings settings = HudSettings.current.get();
		HudCanvas canvas = new HudCanvas(graphics, MESH);
		HudNotice notice = notice(status);
		boolean compass = settings.compass() && status.active(RingCard.HUD)
				&& status.status() != RingStatus.NO_POWER;
		if (compass) {
			// Many potion effects reach in as far as the compass: it goes under them.
			top = Math.max(top, HudRoom.effects(minecraft.player, canvas.width / 2F + Compass.half(canvas.width)));
			float partial = delta.getGameTimeDeltaPartialTick(false);
			float light = HudSettings.showAll.getAsBoolean() ? 1 : 0.75F;
			Compass.draw(canvas, top, minecraft.player.getViewYRot(partial), minecraft.player.getEyePosition(partial),
					markers(status, minecraft, intrusion(minecraft)), light, notice == null);
			drawnEdge = top + Compass.HEIGHT + (notice == null ? Compass.NAME_HEIGHT : 0);
			drawnHalf = Compass.half(canvas.width);
		}
		NetworkPanels panels = new NetworkPanels(canvas, status, notice, top, bossBars);
		if (settings.panels() == HudSettings.Panels.CORNERS) {
			panels.corners(minecraft.player, compass ? Compass.half(canvas.width) : 0);
		} else {
			panels.bottom(minecraft.player);
			if (notice != null) {
				drawnEdge = Math.max(drawnEdge, panels.noticeEdge);
				drawnHalf = NOTICE_HALF;
			}
		}
		canvas.flush();
	}

	/** What pops up now: the start-up message first, then the events in turn. */
	@Nullable
	private static HudNotice notice(RingStatusPayload status) {
		long boot = RingView.bootElapsed();
		if (boot < 0) {
			return HudEvents.QUEUE.current(Util.getMillis());
		}
		if (boot < RingView.LINKED_AT) {
			return new HudNotice(HudIcon.RING, Component.translatable("hud.applied_synapse.boot.linking"), null,
					HudPalette.CYAN);
		}
		boolean online = status.status() == RingStatus.ONLINE;
		return new HudNotice(online ? HudIcon.RING : HudIcon.LINK, status.status().text(), null,
				online ? HudPalette.CYAN : HudPalette.PINK);
	}

	@Nullable
	private static IntrusionAlert intrusion(Minecraft minecraft) {
		NetworkMapPayload map = NetworkMapView.current();
		return map.active() && map.dimension().equals(minecraft.player.level().dimension()) ? map.intrusion() : null;
	}

	private static List<Compass.Marker> markers(RingStatusPayload status, Minecraft minecraft,
			@Nullable IntrusionAlert intrusion) {
		List<Compass.Marker> markers = new ArrayList<>();
		var dimension = minecraft.player.level().dimension();
		for (Waypoint waypoint : status.waypoints()) {
			if (waypoint.pos().dimension().equals(dimension)) {
				markers.add(new Compass.Marker(waypoint.name(), waypoint.pos().pos(), HudPalette.LILA));
			}
		}
		for (RingStatusPayload.MarkView mark : status.marks()) {
			markers.add(new Compass.Marker(mark.owner(), mark.pos(), HudPalette.GOLD));
		}
		if (intrusion != null) {
			markers.add(new Compass.Marker(intrusion.intruderName(),
					new BlockPos(intrusion.x(), intrusion.y(), intrusion.z()), HudPalette.PINK));
		}
		return markers;
	}
}
