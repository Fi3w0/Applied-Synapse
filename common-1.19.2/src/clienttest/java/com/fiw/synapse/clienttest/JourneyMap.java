package com.fiw.synapse.clienttest;

import java.util.List;
import java.util.Map;

import com.fiw.synapse.AppliedSynapse;

import com.google.common.collect.Table;

import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;

import journeymap.client.api.IClientAPI;
import journeymap.client.api.display.Waypoint;

/**
 * JourneyMap's side of {@link MapModScenario}. Its API gives the client API only to plugins, so
 * this reads the instance by reflection.
 */
final class JourneyMap implements MapModScenario.MapMod {
	private static final String IMPL = "journeymap.client.api.impl.ClientAPI";

	private static IClientAPI api() {
		try {
			return (IClientAPI) Class.forName(IMPL).getField("INSTANCE").get(null);
		} catch (ReflectiveOperationException e) {
			throw new IllegalStateException(e);
		}
	}

	@Override
	public void addOwn(BlockPos pos, String name) {
		try {
			api().show(new Waypoint("journeymap", name, Minecraft.getInstance().level.dimension(), pos)
					.setPersistent(false));
		} catch (Exception e) {
			throw new IllegalStateException(e);
		}
	}

	@Override
	public List<String> waypoints() {
		return api().getAllWaypoints().stream().map(Waypoint::getName).toList();
	}

	@Override
	public int deviceMarkers() {
		try {
			var find = Class.forName(IMPL).getDeclaredMethod("getPlugin", String.class);
			find.setAccessible(true);
			Object plugin = find.invoke(api(), AppliedSynapse.MOD_ID);
			int count = 0;
			for (var field : plugin.getClass().getDeclaredFields()) {
				field.setAccessible(true);
				if (field.get(plugin) instanceof Map<?, ?> dimensions) {
					count += dimensions.values().stream().mapToInt(table -> ((Table<?, ?, ?>) table).size()).sum();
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
			ui.getMethod("openFullscreenMap").invoke(manager);
			Minecraft.getInstance().setScreen(null);
			ui.getMethod("openFullscreenMap").invoke(manager);
		} catch (ReflectiveOperationException e) {
			throw new IllegalStateException(e);
		}
	}
}
