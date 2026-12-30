package com.fiw.synapse.core.hud;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;

import org.junit.jupiter.api.Test;

class NoticeQueueTest {
	private final NoticeQueue<String> queue = new NoticeQueue<>();

	@Test
	void showsOneAfterTheOther() {
		queue.add("a", "first", false, 100, 0);
		queue.add("b", "second", false, 100, 0);
		assertEquals("first", queue.current(0));
		assertEquals("first", queue.current(99));
		assertEquals("second", queue.current(100));
		assertEquals(0, queue.age(100));
		assertEquals(60, queue.left(140));
		assertNull(queue.current(200));
	}

	@Test
	void anUrgentOneCutsInButNotOnAnotherUrgentOne() {
		queue.add("a", "calm", false, 100, 0);
		queue.current(0);
		queue.add("b", "alarm", true, 100, 10);
		assertEquals("alarm", queue.current(10));
		queue.add("c", "other alarm", true, 100, 20);
		assertEquals("alarm", queue.current(20));
		assertEquals("other alarm", queue.current(110));
	}

	@Test
	void aRepeatReplacesInsteadOfWaiting() {
		queue.add("a", "one", false, 100, 0);
		queue.current(0);
		queue.add("a", "two", false, 100, 50);
		assertEquals("two", queue.current(50));
		queue.add("b", "x", false, 100, 60);
		queue.add("b", "y", false, 100, 61);
		assertEquals("y", queue.current(1000));
		assertNull(queue.current(2000));
	}

	@Test
	void knowsWhatIsShownAndWaiting() {
		queue.add("a", "a", false, 100, 0);
		queue.add("b", "b", false, 100, 0);
		assertTrue(queue.holds("a", 0) && queue.holds("b", 0));
		assertFalse(queue.holds("a", 150));
		assertTrue(queue.holds("b", 150));
		assertFalse(queue.holds("b", 300));
	}

	@Test
	void aFullQueueDropsTheOldestCalmOne() {
		queue.add("shown", "shown", true, 100, 0);
		queue.current(0);
		queue.add("u", "u", true, 100, 0);
		for (int i = 0; i < 5; i++) {
			queue.add("c" + i, "c" + i, false, 100, 0);
		}
		assertEquals("u", queue.current(100));
		assertEquals("c2", queue.current(200));
	}
}
