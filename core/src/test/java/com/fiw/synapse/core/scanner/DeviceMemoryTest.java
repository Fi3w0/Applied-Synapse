package com.fiw.synapse.core.scanner;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.Test;

class DeviceMemoryTest {
	@Test
	void deviceGoneWithItsChunkIsUnloaded() {
		var memory = new DeviceMemory<String>();
		memory.update(List.of("a", "b"), p -> true, 100);
		Set<String> unloaded = memory.update(List.of("a"), p -> !p.equals("b"), 100);
		assertEquals(Set.of("b"), unloaded);
	}

	@Test
	void deviceGoneFromALoadedChunkIsForgotten() {
		var memory = new DeviceMemory<String>();
		memory.update(List.of("a", "b"), p -> true, 100);
		assertTrue(memory.update(List.of("a"), p -> true, 100).isEmpty());
		// Its chunk unloading later does not bring it back.
		assertTrue(memory.update(List.of("a"), p -> !p.equals("b"), 100).isEmpty());
	}

	@Test
	void unloadedDeviceStaysUntilItsChunkLoadsAgain() {
		var memory = new DeviceMemory<String>();
		memory.update(List.of("a", "b"), p -> true, 100);
		memory.update(List.of("a"), p -> !p.equals("b"), 100);
		assertEquals(Set.of("b"), memory.update(List.of("a"), p -> !p.equals("b"), 100));
		assertTrue(memory.update(List.of("a", "b"), p -> true, 100).isEmpty());
	}

	@Test
	void unloadedDeviceRemovedWhileAwayIsForgottenOnReload() {
		var memory = new DeviceMemory<String>();
		memory.update(List.of("a", "b"), p -> true, 100);
		memory.update(List.of("a"), p -> !p.equals("b"), 100);
		assertTrue(memory.update(List.of("a"), p -> true, 100).isEmpty());
	}

	@Test
	void limitCapsWhatIsRemembered() {
		var memory = new DeviceMemory<String>();
		memory.update(List.of("a", "b", "c", "d"), p -> true, 2);
		Set<String> unloaded = memory.update(List.of(), p -> false, 2);
		assertEquals(2, unloaded.size());
	}

	@Test
	void unchangedScanStillLooksAtUnloadedDevices() {
		var memory = new DeviceMemory<String>();
		memory.update(List.of("a", "b"), p -> true, 100);
		memory.update(List.of("a"), p -> !p.equals("b"), 100);
		assertTrue(memory.remembersAll());
		assertEquals(Set.of("b"), memory.updateUnchanged(p -> !p.equals("b")));
		assertTrue(memory.updateUnchanged(p -> true).isEmpty());
		// What it saw before is still known when a device goes with its chunk.
		assertEquals(Set.of("a"), memory.update(List.of(), p -> !p.equals("a"), 100));
	}

	@Test
	void pastTheLimitNotAllAreRemembered() {
		var memory = new DeviceMemory<String>();
		memory.update(List.of("a", "b", "c"), p -> true, 2);
		assertFalse(memory.remembersAll());
	}
}
