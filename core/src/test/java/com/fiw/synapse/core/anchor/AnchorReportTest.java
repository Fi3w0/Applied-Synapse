package com.fiw.synapse.core.anchor;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;

class AnchorReportTest {
	@Test
	void emptyReportIsNotLoaded() {
		AnchorReport report = AnchorReport.of(3, -2, List.of());
		assertFalse(report.isLoaded());
		assertEquals(3, report.chunkX());
		assertEquals(-2, report.chunkZ());
	}

	@Test
	void ordersActiveKnownOwnersFirstAndDeduplicatesPosition() {
		AnchorReport report = AnchorReport.of(0, 0, List.of(
				new AnchorEntry(10, 64, 5, null, true),
				new AnchorEntry(2, 64, 5, "Zara", false),
				new AnchorEntry(2, 64, 5, "Zara", true),
				new AnchorEntry(8, 64, 5, "alex", true),
				new AnchorEntry(1, 64, 5, "Bob", false)));

		assertTrue(report.isLoaded());
		assertEquals(4, report.anchors().size());
		assertEquals("alex", report.anchors().get(0).owner());
		assertEquals("Zara", report.anchors().get(1).owner());
		assertTrue(report.anchors().get(1).active());
		assertEquals(AnchorEntry.UNKNOWN_OWNER, report.anchors().get(2).owner());
		assertEquals("Bob", report.anchors().get(3).owner());
		assertFalse(report.anchors().get(3).active());
	}
}
