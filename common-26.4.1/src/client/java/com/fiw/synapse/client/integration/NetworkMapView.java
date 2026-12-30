package com.fiw.synapse.client.integration;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

import com.fiw.synapse.core.integration.NetworkMarker;
import com.fiw.synapse.integration.NetworkMapPayload;

import net.minecraft.locale.Language;

/**
 * Client-side cache of the latest {@link NetworkMapPayload} from the server. Optional minimap
 * adapters and the built-in HUD/world-beacon fallback read from here and subscribe to updates.
 */
public final class NetworkMapView {
	private static final List<Runnable> LISTENERS = new CopyOnWriteArrayList<>();
	private static NetworkMapPayload current = NetworkMapPayload.EMPTY;
	private static boolean mapModPresent;

	private NetworkMapView() {
	}

	public static NetworkMapPayload current() {
		return current;
	}

	public static boolean hasMapMod() {
		return mapModPresent;
	}

	public static void markMapModPresent() {
		mapModPresent = true;
	}

	public static void addListener(Runnable listener) {
		LISTENERS.add(listener);
	}

	public static void receive(NetworkMapPayload payload) {
		current = payload == null ? NetworkMapPayload.EMPTY : translated(payload);
		notifyListeners();
	}

	/** The server sends plain names as lang keys; other labels come through as they are. */
	private static NetworkMapPayload translated(NetworkMapPayload payload) {
		Language language = Language.getInstance();
		var markers = payload.markers().stream().map(marker -> new NetworkMarker(marker.x(), marker.y(), marker.z(),
				marker.kind(), language.getOrDefault(marker.label()))).toList();
		return new NetworkMapPayload(payload.active(), payload.dimension(), markers, payload.intrusion(),
				payload.problemCount());
	}

	public static void clear() {
		current = NetworkMapPayload.EMPTY;
		notifyListeners();
	}

	public static void notifyListeners() {
		for (Runnable listener : LISTENERS) {
			listener.run();
		}
	}
}
