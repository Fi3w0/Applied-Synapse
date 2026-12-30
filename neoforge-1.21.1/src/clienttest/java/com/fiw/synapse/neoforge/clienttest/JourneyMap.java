package com.fiw.synapse.neoforge.clienttest;

import java.util.List;
import java.util.Map;

import com.fiw.synapse.AppliedSynapse;

import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;

import journeymap.api.v2.client.IClientAPI;
import journeymap.api.v2.common.waypoint.Waypoint;
import journeymap.api.v2.common.waypoint.WaypointFactory;

/**
 * JourneyMap's side of {@link MapModScenario}. Its API gives the client API only to plugins, so
 * this reads the instance by reflection.
 */
final class JourneyMap implements MapModScenario.MapMod {
	private static final String IMPL = "journeymap.api.client.impl.ClientAPI";

	private static IClientAPI api() {
		try {
			return (IClientAPI) Class.forName(IMPL).getField("INSTANCE").get(null);
		} catch (ReflectiveOperationException e) {
			throw new IllegalStateException(e);
		}
	}

	@Override
	public void addOwn(BlockPos pos, String name) {
		api().addWaypoint("journeymap", WaypointFactory.createClientWaypoint("journeymap", pos, name,
				Minecraft.getInstance().level.dimension(), false));
	}

	@Override
	public List<String> waypoints() {
		return api().getAllWaypoints().stream().map(Waypoint::getName).toList();
	}

	@Override
	public int deviceMarkers() {
		try {
			var find = Class.forName(IMPL).getDeclaredMethod("findPlugin", String.class);
			find.setAccessible(true);
			Object plugin = find.invoke(api(), AppliedSynapse.MOD_ID);
			var registry = plugin.getClass().getDeclaredField("overlayRegistry");
			registry.setAccessible(true);
			Object overlays = registry.get(plugin);
			int count = 0;
			for (var field : overlays.getClass().getDeclaredFields()) {
				field.setAccessible(true);
				if (field.get(overlays) instanceof Map<?, ?> map) {
					count = Math.max(count, map.size());
				}
			}
			return count;
		} catch (ReflectiveOperationException e) {
			throw new IllegalStateException(e);
		}
	}

	@Override
	public void openMap() {
		try {
			Class<?> ui = Class.forName("journeymap.client.ui.UIManager");
			Object manager = ui.getField("INSTANCE").get(null);
			// The first time its news page opens on top.
			ui.getMethod("getOrOpenFullscreenMap").invoke(manager);
			Minecraft.getInstance().setScreen(null);
			ui.getMethod("getOrOpenFullscreenMap").invoke(manager);
		} catch (ReflectiveOperationException e) {
			throw new IllegalStateException(e);
		}
	}
}
