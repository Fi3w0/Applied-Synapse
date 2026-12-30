package com.fiw.synapse.client.integration.adapter;

import java.util.EnumMap;
import java.util.EnumSet;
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

import journeymap.client.api.ClientPlugin;
import journeymap.client.api.IClientAPI;
import journeymap.client.api.IClientPlugin;
import journeymap.client.api.display.Context;
import journeymap.client.api.display.DisplayType;
import journeymap.client.api.display.Displayable;
import journeymap.client.api.display.MarkerOverlay;
import journeymap.client.api.display.Waypoint;
import journeymap.client.api.event.ClientEvent;
import journeymap.client.api.event.RegistryEvent;
import journeymap.client.api.model.MapImage;

/**
 * Optional client-only JourneyMap integration, isolated in one class and discovered by JourneyMap's
 * plugin scanner only when JourneyMap is installed. Never referenced from any other class in this
 * mod, and never writes to JourneyMap's files (all waypoints are non-persistent).
 */
@ClientPlugin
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
		clientApi.subscribe(MOD_ID, EnumSet.of(ClientEvent.Type.MAPPING_STARTED, ClientEvent.Type.MAPPING_STOPPED,
				ClientEvent.Type.REGISTRY));
		NetworkMapView.addListener(this::sync);
	}

	@Override
	public void onEvent(ClientEvent event) {
		if (event.type == ClientEvent.Type.MAPPING_STARTED) {
			mapping = true;
			sync();
		} else if (event.type == ClientEvent.Type.MAPPING_STOPPED) {
			mapping = false;
			clear();
		} else if (event instanceof RegistryEvent.InfoSlotRegistryEvent slots) {
			slots.register(MOD_ID, "integration.applied_synapse.minimap_row", 1000L, JourneyMapAdapter::infoSlot);
		}
	}

	private void clear() {
		shown = null;
		if (api == null) {
			return;
		}
		api.removeAll(MOD_ID);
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
			show(new Waypoint(MOD_ID, point.name(), point.dimension(), point.pos()).setColor(point.rgb())
					.setPersistent(false).setEditable(false));
		}
		if (wanted.map().active() && wanted.markers()) {
			showDevices(wanted.map());
		}
	}

	private void showDevices(NetworkMapPayload map) {
		for (NetworkMarker marker : map.markers()) {
			MarkerOverlay overlay = new MarkerOverlay(MOD_ID, marker.label() + " " + marker.x() + " " + marker.y() + " " + marker.z(),
					new BlockPos(marker.x(), marker.y(), marker.z()), iconFor(marker.kind()));
			overlay.setDimension(map.dimension());
			overlay.setTitle(marker.label());
			overlay.setActiveUIs(EnumSet.of(Context.UI.Minimap, Context.UI.Fullscreen));
			show(overlay);
		}
	}

	private void show(Displayable place) {
		try {
			api.show(place);
		} catch (Exception e) {
			AppliedSynapse.LOGGER.debug("JourneyMap rejected {}: {}", place, e.toString());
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

	private static String infoSlot() {
		Component line = MapStatusLine.current();
		return line == null ? "" : line.getString();
	}
}
