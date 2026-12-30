package com.fiw.synapse.clienttest;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.stream.Stream;

import javax.imageio.ImageIO;

import com.fiw.synapse.client.ring.RingPalette;

import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;


import dev.ftb.mods.ftbchunks.api.FTBChunksAPI;
import dev.ftb.mods.ftbchunks.api.client.event.MapIconEvent;
import dev.ftb.mods.ftbchunks.api.client.icon.MapIcon;
import dev.ftb.mods.ftbchunks.api.client.icon.MapType;
import dev.ftb.mods.ftbchunks.api.client.waypoint.Waypoint;
import dev.ftb.mods.ftbchunks.api.client.waypoint.WaypointManager;
import dev.ftb.mods.ftbchunks.client.FTBChunksClient;
import dev.ftb.mods.ftbchunks.client.gui.LargeMapScreen;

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
		// Ours are icons on this version: FTB Chunks would save a waypoint to its files.
		return Stream.concat(manager().getAllWaypoints().stream().map(Waypoint::getName),
				ours().filter(icon -> icon.endsWith("followed=true]"))
						.map(icon -> icon.replaceAll(".* name=(.*), rgb=.*", "$1"))).toList();
	}

	@Override
	public int deviceMarkers() {
		return (int) ours().filter(icon -> icon.endsWith("followed=false]")).count();
	}

	/** Asks for the map's icons as FTB Chunks does, and gives ours as text. */
	private static Stream<String> ours() {
		List<MapIcon> icons = new ArrayList<>();
		MapIconEvent.LARGE_MAP.invoker().accept(new MapIconEvent(
				Minecraft.getInstance().level.dimension(), icons, MapType.LARGE_MAP));
		return icons.stream().filter(icon -> icon.getClass().getName().startsWith("com.fiw.synapse"))
				.map(Object::toString);
	}

	@Override
	public void openMap() {
		LargeMapScreen.openMap();
	}

	/** The network's info row, among those FTB Chunks chose to show. */
	@Override
	public String missing() {
		try {
			var renderer = FTBChunksClient.INSTANCE;
			var field = renderer.getClass().getDeclaredField("sortedComponents");
			field.setAccessible(true);
			boolean row = ((Collection<?>) field.get(renderer)).stream()
					.anyMatch(component -> component.getClass().getName().startsWith("com.fiw.synapse"));
			if (!row) {
				return "no network row under the minimap";
			}
			return hasBrackets() ? "" : "no teal corners around the minimap";
		} catch (ReflectiveOperationException | IOException e) {
			throw new IllegalStateException(e);
		}
	}

	/** Two horizontal strokes per edge, each at least four GUI pixels, in the default map layout. */
	private static boolean hasBrackets() throws IOException {
		var file = new File(Minecraft.getInstance().gameDirectory, "screenshots/map_mod-minimap.png");
		var picture = ImageIO.read(file);
		int rows = 0;
		for (int y = 0; y < picture.getHeight(); y++) {
			int run = 0;
			int strokes = 0;
			for (int x = 0; x < picture.getWidth(); x++) {
				run = picture.getRGB(x, y) == RingPalette.TEAL_DIM ? run + 1 : 0;
				if (run == 4) {
					strokes++;
				}
			}
			if (strokes >= 2) {
				rows++;
			}
		}
		return rows >= 2;
	}
}
