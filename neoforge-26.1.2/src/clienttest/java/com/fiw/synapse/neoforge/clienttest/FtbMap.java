package com.fiw.synapse.neoforge.clienttest;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;

import net.neoforged.neoforge.common.NeoForge;

import dev.ftb.mods.ftbchunks.api.FTBChunksAPI;
import dev.ftb.mods.ftbchunks.api.client.event.AddMapIconEvent;
import dev.ftb.mods.ftbchunks.api.client.icon.MapIcon;
import dev.ftb.mods.ftbchunks.api.client.icon.MapType;
import dev.ftb.mods.ftbchunks.api.client.waypoint.Waypoint;
import dev.ftb.mods.ftbchunks.api.client.waypoint.WaypointManager;
import dev.ftb.mods.ftbchunks.api.neoforge.FTBChunksClientEvent;
import dev.ftb.mods.ftbchunks.client.FTBChunksClient;
import dev.ftb.mods.ftbchunks.client.gui.map.LargeMapScreen;

/** FTB Chunks' side of {@link MapModScenario}. Loaded only next to it. */
final class FtbMap implements MapModScenario.MapMod {
	private static WaypointManager manager() {
		return FTBChunksAPI.clientApi().getWaypointManager().orElseThrow();
	}

	@Override
	public void addOwn(BlockPos pos, String name) {
		manager().addWaypointAt(pos, name);
	}

	@Override
	public List<String> waypoints() {
		return manager().getAllWaypoints().stream().map(Waypoint::getName).toList();
	}

	/** Asks for the map's icons as FTB Chunks does. */
	@Override
	public int deviceMarkers() {
		List<MapIcon> icons = new ArrayList<>();
		NeoForge.EVENT_BUS.post(new FTBChunksClientEvent.MapIcon(new AddMapIconEvent.Data(
				Minecraft.getInstance().level.dimension(), icons::add, MapType.LARGE_MAP)));
		return (int) icons.stream().filter(icon -> icon.getClass().getName().startsWith("com.fiw.synapse")).count();
	}

	@Override
	public void openMap() {
		LargeMapScreen.openMap();
	}

	/** The network's info row, among those FTB Chunks chose to show. */
	@Override
	public String missing() {
		try {
			var renderer = FTBChunksClient.INSTANCE.getMinimapRenderer();
			var field = renderer.getClass().getDeclaredField("sortedComponents");
			field.setAccessible(true);
			boolean row = ((Collection<?>) field.get(renderer)).stream()
					.anyMatch(component -> component.getClass().getName().startsWith("com.fiw.synapse"));
			return row ? "" : "no network row under the minimap";
		} catch (ReflectiveOperationException e) {
			throw new IllegalStateException(e);
		}
	}
}
