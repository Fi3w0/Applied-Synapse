package com.fiw.synapse.client.integration.adapter;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;

import com.fiw.synapse.AppliedSynapse;
import com.fiw.synapse.client.integration.MapPoint;
import com.fiw.synapse.client.integration.MapStatusLine;
import com.fiw.synapse.client.integration.NetworkMapView;
import com.fiw.synapse.client.ring.RingPalette;
import com.fiw.synapse.client.ring.RingView;
import com.fiw.synapse.core.integration.NetworkMarker;
import com.fiw.synapse.core.integration.NetworkMarkerKind;
import com.fiw.synapse.integration.NetworkMapPayload;

import com.mojang.blaze3d.platform.NativeImage;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;

import journeymap.api.v2.client.IClientAPI;
import journeymap.api.v2.client.IClientPlugin;
import journeymap.api.v2.common.Context;
import journeymap.api.v2.client.display.DisplayType;
import journeymap.api.v2.client.display.MarkerOverlay;
import journeymap.api.v2.client.event.MappingEvent;
import journeymap.api.v2.client.model.MapImage;
import journeymap.api.v2.common.JourneyMapPlugin;
import journeymap.api.v2.common.event.ClientEventRegistry;
import journeymap.api.v2.common.waypoint.WaypointFactory;

/**
 * Optional client-only JourneyMap integration, isolated in one class and discovered by JourneyMap's
 * plugin scanner only when JourneyMap is installed. Never referenced from any other class in this
 * mod, and never writes to JourneyMap's files (all waypoints are non-persistent).
 */
@JourneyMapPlugin(apiVersion = IClientAPI.API_VERSION, dependencies = {}, require = false)
public final class JourneyMapAdapter implements IClientPlugin {
	private static final String MOD_ID = AppliedSynapse.MOD_ID;
	private static final int ICON_SIZE = 8;

	private final Map<NetworkMarkerKind, MapImage> icons = new EnumMap<>(NetworkMarkerKind.class);
	private IClientAPI api;
	private boolean mapping;
	/** What is on the map now; null when that is not known. */
	private Shown shown;

	private record Shown(List<MapPoint> points, NetworkMapPayload map, boolean markers) {
	}

	public JourneyMapAdapter() {
	}

	@Override
	public String getModId() {
		return MOD_ID;
	}

	@Override
	public void initialize(IClientAPI clientApi) {
		this.api = clientApi;
		ClientEventRegistry.MAPPING_EVENT.subscribe(MOD_ID, this::onMapping);
		ClientEventRegistry.INFO_SLOT_REGISTRY_EVENT.subscribe(MOD_ID,
				event -> event.register(MOD_ID, Component.translatable("integration.applied_synapse.minimap_row"),
						1000L, JourneyMapAdapter::infoSlot));
		NetworkMapView.addListener(this::sync);
	}

	private void onMapping(MappingEvent event) {
		if (event.getStage() == MappingEvent.Stage.MAPPING_STARTED) {
			mapping = true;
			sync();
		} else if (event.getStage() == MappingEvent.Stage.MAPPING_STOPPED) {
			mapping = false;
			clear();
		}
	}

	private void clear() {
		shown = null;
		if (api == null) {
			return;
		}
		api.removeAll(MOD_ID);
		api.removeAllWaypoints(MOD_ID);
	}

	private void sync() {
		if (!mapping || api == null) {
			return;
		}
		// The ring reports every second: only a change is worth drawing the map again.
		Shown wanted = new Shown(MapPoint.current(),
				RingView.status().worn() ? NetworkMapView.current() : NetworkMapPayload.EMPTY,
				api.playerAccepts(MOD_ID, DisplayType.Marker));
		if (wanted.equals(shown)) {
			return;
		}
		clear();
		shown = wanted;
		for (MapPoint point : wanted.points()) {
			var waypoint = WaypointFactory.createWaypoint(MOD_ID, point.pos(), point.name(), point.dimension(),
					false);
			waypoint.setColor(point.rgb());
			api.addWaypoint(MOD_ID, waypoint);
		}
		if (wanted.map().active() && wanted.markers()) {
			showDevices(wanted.map());
		}
	}

	private void showDevices(NetworkMapPayload map) {
		for (NetworkMarker marker : map.markers()) {
			MarkerOverlay overlay = new MarkerOverlay(MOD_ID,
					new BlockPos(marker.x(), marker.y(), marker.z()), iconFor(marker.kind()));
			overlay.setDimension(map.dimension());
			overlay.setTitle(marker.label());
			overlay.setActiveUIs(Context.UI.Minimap, Context.UI.Fullscreen);
			try {
				api.show(overlay);
			} catch (Exception e) {
				AppliedSynapse.LOGGER.debug("JourneyMap rejected marker {}: {}", marker.label(), e.toString());
			}
		}
	}

	private MapImage iconFor(NetworkMarkerKind kind) {
		return icons.computeIfAbsent(kind, k -> {
			NativeImage image = new NativeImage(ICON_SIZE, ICON_SIZE, true);
			int border = RingPalette.OUTLINE;
			int fill = k.color();
			for (int y = 0; y < ICON_SIZE; y++) {
				for (int x = 0; x < ICON_SIZE; x++) {
					boolean edge = x == 0 || y == 0 || x == ICON_SIZE - 1 || y == ICON_SIZE - 1;
					image.setPixelRGBA(x, y, abgr(edge ? border : fill));
				}
			}
			return new MapImage(image).centerAnchors().setDisplayWidth(8).setDisplayHeight(8);
		});
	}

	/** {@code NativeImage} keeps red and blue the other way round. */
	private static int abgr(int argb) {
		return argb & 0xFF00FF00 | (argb & 0xFF) << 16 | argb >> 16 & 0xFF;
	}

	private static Component infoSlot() {
		Component line = MapStatusLine.current();
		return line == null ? Component.empty() : line;
	}
}
