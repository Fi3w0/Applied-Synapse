package com.fiw.synapse.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashSet;
import java.util.List;

import org.junit.jupiter.api.Test;

class HarvestTest {
	@Test
	void speedCardsShortenTheInterval() {
		HarvestSettings settings = HarvestSettings.DEFAULT;
		assertEquals(40, settings.interval(0));
		assertEquals(8, settings.interval(4));
		assertEquals(1, new HarvestSettings(2, 1, 1, 1, 0, true, 0).interval(4));
	}

	@Test
	void everyCardAddsEnergy() {
		assertEquals(8.0, HarvestSettings.DEFAULT.energy(0, 0));
		assertEquals(56.0, HarvestSettings.DEFAULT.energy(4, 2));
	}

	@Test
	void verticalPlaneCoversACentredSquare() {
		assertEquals(List.of(new HarvestArea.Offset(0, 0)), HarvestArea.offsets(0, 0, 0));
		List<HarvestArea.Offset> area = HarvestArea.offsets(0, 0, 4);
		assertEquals(81, new HashSet<>(area).size());
		assertTrue(area.contains(new HarvestArea.Offset(-4, 4)));
	}

	@Test
	void sidewaysPlaneReachesForwardOnly() {
		List<HarvestArea.Offset> area = HarvestArea.offsets(0, -1, 1);
		assertEquals(9, new HashSet<>(area).size());
		assertTrue(area.contains(new HarvestArea.Offset(0, 0)));
		assertTrue(area.contains(new HarvestArea.Offset(1, -2)));
		assertFalse(area.contains(new HarvestArea.Offset(0, 1)));
	}

	@Test
	void standardAreasAreCachedWithoutReallocation() {
		assertSame(HarvestArea.offsets(0, 0, 4), HarvestArea.offsets(0, 0, 4));
		assertSame(HarvestArea.offsets(1, 0, 2), HarvestArea.offsets(1, 0, 2));
		assertSame(HarvestArea.offsets(0, -1, 4), HarvestArea.offsets(0, -1, 4));
	}
}
