package com.fiw.synapse.client.integration;

import java.util.ArrayList;
import java.util.List;

import com.fiw.synapse.client.ring.RingPalette;
import com.fiw.synapse.client.ring.RingView;
import com.fiw.synapse.integration.NetworkMapPayload;
import com.fiw.synapse.ring.RingStatusPayload;

import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;

/** A place a worn ring shows on every map: a waypoint, a teammate's mark or an intruder. */
public record MapPoint(BlockPos pos, ResourceKey<Level> dimension, String name, int rgb, boolean intruder) {
	/** What the last answer came from. The world beacons ask every frame, and it changes about once a second. */
	private record Source(RingStatusPayload status, NetworkMapPayload map, ResourceKey<Level> here) {
		boolean is(RingStatusPayload status, NetworkMapPayload map, ResourceKey<Level> here) {
			return this.status == status && this.map == map && this.here == here;
		}
	}

	private static Source source = new Source(null, null, null);
	private static List<MapPoint> last = List.of();

	/** What to show now, empty without a worn ring. Waypoints may be in other dimensions. */
	public static List<MapPoint> current() {
		var player = Minecraft.getInstance().player;
		var status = RingView.status();
		if (player == null || !status.worn()) {
			return List.of();
		}
		ResourceKey<Level> here = player.level().dimension();
		var map = NetworkMapView.current();
		if (!source.is(status, map, here)) {
			last = list(status, map, here);
			source = new Source(status, map, here);
		}
		return last;
	}

	private static List<MapPoint> list(RingStatusPayload status, NetworkMapPayload map, ResourceKey<Level> here) {
		List<MapPoint> points = new ArrayList<>();
		status.waypoints().forEach(point -> points.add(
				new MapPoint(point.pos().pos(), point.pos().dimension(), point.name(), rgb(RingPalette.TEAL), false)));
		status.marks().forEach(mark -> points.add(
				new MapPoint(mark.pos(), here, mark.owner(), rgb(RingPalette.GOLD), false)));
		var alert = map.intrusion();
		if (map.active() && alert != null && map.dimension().equals(here)) {
			points.add(new MapPoint(new BlockPos(alert.x(), alert.y(), alert.z()), here, alert.intruderName(),
					rgb(RingPalette.RED), true));
		}
		return List.copyOf(points);
	}

	private static int rgb(int argb) {
		return argb & 0xFFFFFF;
	}
}
