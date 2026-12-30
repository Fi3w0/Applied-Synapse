package com.fiw.synapse.core.integration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.util.List;

import org.junit.jupiter.api.Test;

final class NetworkMapMathTest {
	@Test
	void problemOverridesNormalMarkerAndCapsByDistance() {
		List<NetworkMarker> raw = List.of(
				new NetworkMarker(10, 64, 0, NetworkMarkerKind.DRIVE, "ME Drive"),
				new NetworkMarker(10, 64, 0, NetworkMarkerKind.PROBLEM, "No channel"),
				new NetworkMarker(50, 64, 0, NetworkMarkerKind.CRAFTING_CPU, "CPU"),
				new NetworkMarker(5, 64, 0, NetworkMarkerKind.SECURITY_STATION, "Security"));
		List<NetworkMarker> result = NetworkMapMath.dedupeAndCap(raw, 0, 0, 2);
		assertEquals(2, result.size());
		assertEquals(NetworkMarkerKind.SECURITY_STATION, result.get(0).kind());
		assertEquals(NetworkMarkerKind.PROBLEM, result.get(1).kind());
		assertEquals("No channel", result.get(1).label());
	}

	@Test
	void nearestIntruderRespectsRangeAndDisabled() {
		List<NetworkMapMath.Pos3> nodes = List.of(new NetworkMapMath.Pos3(0, 64, 0));
		List<NetworkMapMath.Candidate> candidates = List.of(
				new NetworkMapMath.Candidate("Far", 40.5, 64.5, 0.5),
				new NetworkMapMath.Candidate("Close", 10.5, 64.5, 0.5));
		IntrusionAlert alert = NetworkMapMath.nearestIntruder(candidates, nodes, 24);
		assertNotNull(alert);
		assertEquals("Close", alert.intruderName());
		assertEquals(10, alert.x());

		assertNull(NetworkMapMath.nearestIntruder(candidates, nodes, 5));
		assertNull(NetworkMapMath.nearestIntruder(candidates, nodes, 0));
		assertNull(NetworkMapMath.nearestIntruder(candidates, List.of(), 24));
	}
}
