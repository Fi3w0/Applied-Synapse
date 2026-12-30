package com.fiw.synapse.neoforge.clienttest;

import java.util.ArrayList;
import java.util.List;

import com.fiw.synapse.AppliedSynapse;
import com.fiw.synapse.client.hud.HudRoom;

import net.minecraft.core.BlockPos;

import xaero.common.minimap.waypoints.Waypoint;
import xaero.hud.minimap.BuiltInHudModules;
import xaero.hud.minimap.waypoint.WaypointColor;
import xaero.hud.minimap.world.MinimapWorld;

/** Xaero's Minimap's side of {@link MapModScenario}. It has no full map and takes no device markers from us. */
final class XaeroMap implements MapModScenario.MapMod {
	private static MinimapWorld world() {
		return BuiltInHudModules.MINIMAP.getCurrentSession().getWorldManager().getAutoWorld();
	}

	@Override
	public void addOwn(BlockPos pos, String name) {
		world().getCurrentWaypointSet().add(new Waypoint(pos.getX(), pos.getY(), pos.getZ(), name, "M",
				WaypointColor.GREEN));
	}

	@Override
	public List<String> waypoints() {
		List<String> names = new ArrayList<>();
		world().getCurrentWaypointSet().getWaypoints().forEach(point -> names.add(point.getName()));
		world().getContainer().getThirdPartyWaypointManager().get(AppliedSynapse.id("me_ring")).getWaypoints().values()
				.forEach(point -> names.add(point.getName()));
		return names;
	}

	@Override
	public boolean showsDevices() {
		return false;
	}

	@Override
	public int deviceMarkers() {
		return 0;
	}

	/** The HUD's upper left pane, 92 wide and 34 high, has to go under the minimap that is there by default. */
	@Override
	public String missing() {
		HudRoom.Box map = HudRoom.minimap.get();
		if (map == null || map.right() - map.left() < 30 || map.bottom() - map.top() < 30) {
			return "the HUD does not know where the minimap is: " + map;
		}
		float y = HudRoom.underMinimap(14, 92, 18, 34);
		return y >= map.bottom() ? "" : "the HUD's pane at " + y + " lies on the minimap " + map;
	}

	@Override
	public void openMap() {
	}
}
