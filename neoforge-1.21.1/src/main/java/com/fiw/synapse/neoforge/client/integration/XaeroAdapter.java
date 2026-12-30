package com.fiw.synapse.neoforge.client.integration;

import java.util.List;

import com.fiw.synapse.AppliedSynapse;
import com.fiw.synapse.client.hud.HudRoom;
import com.fiw.synapse.client.integration.MapPoint;
import com.fiw.synapse.client.integration.NetworkMapView;

import net.minecraft.resources.ResourceLocation;

import xaero.common.minimap.waypoints.Waypoint;
import xaero.hud.minimap.BuiltInHudModules;
import xaero.hud.minimap.waypoint.WaypointColor;
import xaero.hud.minimap.waypoint.WaypointPurpose;
import xaero.hud.minimap.waypoint.thirdparty.ThirdPartyWaypoints;

/**
 * Optional client-only Xaero's Minimap integration, isolated in one class and loaded only when
 * {@code xaerominimap} is present. Xaero has no public API: this uses the waypoint list it keeps
 * for other mods (its own Waystones support fills one the same way), which it never writes to the
 * player's waypoint files. When those classes change, this turns itself off with one log line.
 */
public final class XaeroAdapter {
	private static final ResourceLocation ORIGIN = AppliedSynapse.id("me_ring");

	/** Xaero's list for the dimension the player is in, and what we put there. */
	private static ThirdPartyWaypoints filled;
	private static List<MapPoint> shown = List.of();
	private static boolean broken;

	private XaeroAdapter() {
	}

	public static void register() {
		NetworkMapView.addListener(XaeroAdapter::refresh);
		HudRoom.minimap = XaeroAdapter::minimap;
	}

	private static void refresh() {
		if (broken) {
			return;
		}
		try {
			sync();
		} catch (LinkageError | RuntimeException e) {
			giveUp(e);
		}
	}

	private static void giveUp(Throwable e) {
		broken = true;
		AppliedSynapse.LOGGER.warn("This version of Xaero's Minimap is not supported: "
				+ "ring waypoints stay off its map ({})", e.toString());
	}

	/** Where Xaero drew its minimap last, so that the ring's HUD stays clear of it. */
	private static HudRoom.Box minimap() {
		if (broken) {
			return null;
		}
		try {
			var session = BuiltInHudModules.MINIMAP.getCurrentSession();
			if (session == null || !session.isActive()) {
				return null;
			}
			var drawn = BuiltInHudModules.MINIMAP.getPushState();
			return new HudRoom.Box(drawn.x, drawn.y, drawn.x + drawn.w, drawn.y + drawn.h);
		} catch (LinkageError | RuntimeException e) {
			giveUp(e);
			return null;
		}
	}

	private static void sync() {
		var session = BuiltInHudModules.MINIMAP.getCurrentSession();
		var world = session == null ? null : session.getWorldManager().getAutoWorld();
		if (world == null) {
			// Between worlds. The lists went with the old session.
			filled = null;
			shown = List.of();
			return;
		}
		ThirdPartyWaypoints list = world.getContainer().getThirdPartyWaypointManager().get(ORIGIN);
		List<MapPoint> points = MapPoint.current().stream()
				.filter(point -> point.dimension().equals(world.getDimId())).toList();
		if (list == filled && points.equals(shown)) {
			return;
		}
		if (filled != null && filled != list) {
			// The dimension left behind: its marks may be old by the time the player is back.
			filled.clear();
		}
		list.clear();
		for (int i = 0; i < points.size(); i++) {
			list.add(Integer.toString(i), waypoint(points.get(i)));
		}
		filled = list;
		shown = points;
	}

	private static Waypoint waypoint(MapPoint point) {
		String name = point.name();
		String symbol = name.isBlank() ? "?" : name.strip().substring(0, name.strip().offsetByCodePoints(0, 1));
		return new Waypoint(point.pos().getX(), point.pos().getY(), point.pos().getZ(), name, symbol,
				nearest(point.rgb()), WaypointPurpose.NORMAL);
	}

	/** Xaero has a fixed set of colours: the one closest to ours. */
	private static WaypointColor nearest(int rgb) {
		WaypointColor best = WaypointColor.WHITE;
		int bestDistance = Integer.MAX_VALUE;
		for (WaypointColor color : WaypointColor.values()) {
			int red = (color.getHex() >> 16 & 0xFF) - (rgb >> 16 & 0xFF);
			int green = (color.getHex() >> 8 & 0xFF) - (rgb >> 8 & 0xFF);
			int blue = (color.getHex() & 0xFF) - (rgb & 0xFF);
			int distance = red * red + green * green + blue * blue;
			if (distance < bestDistance) {
				bestDistance = distance;
				best = color;
			}
		}
		return best;
	}
}
