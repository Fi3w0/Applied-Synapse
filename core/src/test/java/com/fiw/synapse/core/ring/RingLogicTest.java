package com.fiw.synapse.core.ring;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;

class RingLogicTest {
	@Test
	void farDistancesStayShort() {
		assertEquals("6 m", Distance.text(6.4));
		assertEquals("9999 m", Distance.text(9_999.4));
		assertEquals("10 km", Distance.text(9_999.6));
		assertEquals("42426 km", Distance.text(42_426_406));
	}

	@Test
	void bearingFollowsMinecraftYaw() {
		assertEquals(0, Bearing.yawTo(0, 1), 1e-9); // south
		assertEquals(90, Bearing.yawTo(-1, 0), 1e-9); // west
		assertEquals(-90, Bearing.yawTo(1, 0), 1e-9); // east
		// Facing south, a target to the east is on the left.
		assertEquals(-90, Bearing.relative(0, 1, 0), 1e-9);
		assertEquals(-180, Bearing.wrap(180), 1e-9);
		assertEquals(170, Bearing.wrap(-190), 1e-9);
	}

	@Test
	void settingsCountCards() {
		RingSettings settings = RingSettings.DEFAULT;
		assertEquals(1, settings.batteryMultiplier(0, 0, 0));
		assertEquals(1 + 2 + 8, settings.batteryMultiplier(2, 1, 0));
		assertEquals(65, settings.batteryMultiplier(0, 0, 1));
		assertEquals(3 * 20, settings.idleCost(3), 1e-9);
		assertEquals(0, settings.idleCost(-1), 1e-9);
	}

	@Test
	void marksExpireAndKeepTheNewestPerPlayer() {
		MarkBoard<String, Integer> board = new MarkBoard<>();
		for (int i = 0; i < 4; i++) {
			board.add("a", "A", i, i, 100);
		}
		board.add("b", "B", 9, 0, 10);
		List<Integer> places = board.live(5).stream().map(MarkBoard.Mark::place).toList();
		assertEquals(List.of(1, 2, 3, 9), places);
		assertEquals(3, board.live(50).size());
		assertTrue(board.remove("a", place -> place == 2));
		assertEquals(2, board.live(50).size());
		assertTrue(board.isEmpty(200));
	}

	@Test
	void pylonChargesByRateAndRoom() {
		PylonSettings pylon = PylonSettings.DEFAULT;
		assertEquals(2_000 * 10, pylon.charge(1e9, 10), 1e-9);
		assertEquals(500, pylon.charge(500, 10), 1e-9);
		assertEquals(0, pylon.charge(-1, 10), 1e-9);
		assertEquals(2_000, pylon.charge(1e9, 0), 1e-9);
	}
}
