package com.fiw.synapse.core.p2p;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Optional;

import org.junit.jupiter.api.Test;

final class P2PFrequencyTest {
	@Test
	void parsesAndFormatsHexFrequencies() {
		assertEquals("----", P2PFrequency.format((short) 0));
		assertEquals("00A5", P2PFrequency.format((short) 0x00A5));
		assertEquals("FFFF", P2PFrequency.format((short) 0xFFFF));

		assertEquals(Optional.of((short) 0x1A2B), P2PFrequency.parse("1a2b"));
		assertEquals(Optional.of((short) 0x00FF), P2PFrequency.parse("0xFF"));
		assertEquals(Optional.of((short) 0xABCD), P2PFrequency.parse("#abcd"));
		assertEquals(Optional.of((short) 0), P2PFrequency.parse("0000"));
		assertTrue(P2PFrequency.parse("").isEmpty());
		assertTrue(P2PFrequency.parse("12345").isEmpty());
		assertTrue(P2PFrequency.parse("ZZZZ").isEmpty());
	}

	@Test
	void extractsFourNibblesInOrder() {
		short freq = (short) 0x3A0F;
		assertEquals(0x3, P2PFrequency.nibble(freq, 0));
		assertEquals(0xA, P2PFrequency.nibble(freq, 1));
		assertEquals(0x0, P2PFrequency.nibble(freq, 2));
		assertEquals(0xF, P2PFrequency.nibble(freq, 3));
	}
}
