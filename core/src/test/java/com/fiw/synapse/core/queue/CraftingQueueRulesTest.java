package com.fiw.synapse.core.queue;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

final class CraftingQueueRulesTest {
	@Test
	void classifiesPlansAgainstCpuCapacityAndBusyState() {
		assertEquals(QueueDecision.FAIL_MISSING_ITEMS,
				CraftingQueueRules.classify(true, 100, 1024, 1, 0));
		assertEquals(QueueDecision.WAIT_FOR_CPU,
				CraftingQueueRules.classify(false, 100, 0, 0, 0));
		assertEquals(QueueDecision.FAIL_TOO_BIG,
				CraftingQueueRules.classify(false, 4096, 1024, 2, 2));
		assertEquals(QueueDecision.WAIT_FOR_CPU,
				CraftingQueueRules.classify(false, 512, 1024, 1, 1));
		assertEquals(QueueDecision.WAIT_FOR_CPU,
				CraftingQueueRules.classify(true, 512, 1024, 1, 1));
		assertEquals(QueueDecision.WAIT_FOR_CPU,
				CraftingQueueRules.classify(true, 100, 0, 0, 0));
		assertEquals(QueueDecision.START_NOW,
				CraftingQueueRules.classify(false, 512, 1024, 2, 1));
	}

	@Test
	void acceptsOnlyAmountsInRange() {
		assertFalse(CraftingQueueRules.validAmount(0, 1));
		assertFalse(CraftingQueueRules.validAmount(-10, 1));
		assertTrue(CraftingQueueRules.validAmount(CraftingQueueRules.MAX_AMOUNT, 1));
		assertFalse(CraftingQueueRules.validAmount(CraftingQueueRules.MAX_AMOUNT + 1, 1));
		assertTrue(CraftingQueueRules.validAmount(CraftingQueueRules.MAX_AMOUNT * 1000, 1000));
		assertFalse(CraftingQueueRules.validAmount(Long.MAX_VALUE, 1000));
	}

	@Test
	void reordersQueueSafely() {
		List<String> list = new ArrayList<>(List.of("A", "B", "C"));
		assertEquals(0, CraftingQueueRules.move(list, 1, -1));
		assertEquals(List.of("B", "A", "C"), list);
		assertEquals(2, CraftingQueueRules.move(list, 1, 1));
		assertEquals(List.of("B", "C", "A"), list);
		assertEquals(0, CraftingQueueRules.move(list, 0, -1));
		assertEquals(List.of("B", "C", "A"), list);
	}
}
