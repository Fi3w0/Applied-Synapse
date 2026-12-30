package com.fiw.synapse.core.census;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;

class CensusReportTest {
	@Test
	void sortsByEachMetricAndRespectsLimit() {
		NetworkEntry smallBusy = NetworkEntry.of(1, "Alex", "minecraft:overworld", 0, 64, 0,
				12, 1, 50, 0, 0, List.of(
						new DeviceLoad("ME Import Bus", 4, 4, 5, 0),
						new DeviceLoad("ME Cable", 8, 0, 0, 0)));
		NetworkEntry bigQuiet = NetworkEntry.of(2, "Bob", "minecraft:overworld", 100, 64, 0,
				120, 4, 20, 1, 0, List.of());
		NetworkEntry storageHeavy = NetworkEntry.of(3, "Cara", "minecraft:the_nether", 10, 70, -5,
				30, 2, 500, 4, 2, List.of(
						new DeviceLoad("ME Export Bus", 1, 1, 20, 0)));

		List<NetworkEntry> all = List.of(smallBusy, bigQuiet, storageHeavy);

		CensusReport bySize = CensusReport.build(all, CensusSort.SIZE, 2, false);
		assertEquals(3, bySize.totalNetworks());
		assertEquals(162, bySize.totalNodes());
		assertEquals(570, bySize.totalItemTypes());
		assertEquals(5, bySize.totalCpus());
		assertEquals(2, bySize.totalBusyCpus());
		assertEquals(List.of(2, 3), bySize.entries().stream().map(NetworkEntry::serial).toList());

		CensusReport byTypes = CensusReport.build(all, CensusSort.TYPES, 10, false);
		assertEquals(3, byTypes.entries().get(0).serial());

		CensusReport byCpus = CensusReport.build(all, CensusSort.CPUS, 10, false);
		assertEquals(3, byCpus.entries().get(0).serial());

		CensusReport byBusy = CensusReport.build(all, CensusSort.BUSY, 10, false);
		assertEquals(1, byBusy.entries().get(0).serial());
		assertEquals("4x ME Import Bus (1/5t)",
				CensusReport.formatBusiest(byBusy.entries().get(0).busiestDevices(), false));
	}

	@Test
	void prefersMeasuredTickTimingWhenEnabledAndCapsTopDevices() {
		NetworkEntry timed = NetworkEntry.of(7, null, "minecraft:overworld", 1, 2, 3,
				10, 1, 5, 0, 0, List.of(
						new DeviceLoad("Slow Bus", 1, 1, 40, 1_500_000L),
						new DeviceLoad("Fast Bus", 5, 5, 1, 20_000L),
						new DeviceLoad("Mid Bus", 2, 2, 5, 80_000L),
						new DeviceLoad("Tiny Bus", 1, 1, 10, 5_000L)));

		assertEquals(NetworkEntry.UNKNOWN_OWNER, timed.owner());
		assertEquals(NetworkEntry.MAX_BUSIEST_DEVICES, timed.busiestDevices().size());
		assertEquals("Slow Bus", timed.busiestDevices().get(0).name());
		assertEquals("Mid Bus", timed.busiestDevices().get(1).name());
		assertEquals("Fast Bus", timed.busiestDevices().get(2).name());
		assertEquals("1x Slow Bus (1.5ms), 2x Mid Bus (80us), 5x Fast Bus (20us)",
				CensusReport.formatBusiest(timed.busiestDevices(), true));
		assertTrue(CensusReport.formatBusiest(List.of(), false).contains("none"));
	}
}
