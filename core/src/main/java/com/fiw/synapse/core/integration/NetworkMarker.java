package com.fiw.synapse.core.integration;

/** One network marker sent from the server to the client for minimaps and overlays. */
public record NetworkMarker(int x, int y, int z, NetworkMarkerKind kind, String label) {
}
