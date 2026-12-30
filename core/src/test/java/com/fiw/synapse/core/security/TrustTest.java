package com.fiw.synapse.core.security;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.Test;

class TrustTest {
	private static final UUID OWNER = UUID.randomUUID();
	private static final UUID FRIEND = UUID.randomUUID();
	private static final UUID STRANGER = UUID.randomUUID();

	@Test
	void ownerIsTrustedAndCannotBeAdded() {
		var trust = new TrustList(OWNER, "Owner");
		assertTrue(trust.isTrusted(OWNER));
		assertEquals(TrustList.AddResult.OWNER, trust.add(OWNER, "Owner"));
		assertFalse(trust.isTrusted(FRIEND));
		assertEquals(TrustList.AddResult.ADDED, trust.add(FRIEND, "Friend"));
		assertEquals(TrustList.AddResult.ALREADY, trust.add(FRIEND, "Friend2"));
		assertEquals(Map.of(FRIEND, "Friend2"), trust.trusted());
		assertTrue(trust.remove(FRIEND));
		assertFalse(trust.isTrusted(FRIEND));
		assertFalse(trust.remove(FRIEND));
	}

	@Test
	void membersKeepTheirNewName() {
		var trust = new TrustList(OWNER, "Owner");
		trust.add(FRIEND, "Friend");
		assertFalse(trust.seen(OWNER, "Owner"));
		assertFalse(trust.seen(FRIEND, "Friend"));
		assertTrue(trust.seen(OWNER, "Owner2"));
		assertTrue(trust.seen(FRIEND, "Friend2"));
		assertEquals("Owner2", trust.ownerName());
		assertFalse(trust.seen(STRANGER, "Stranger"));
		assertEquals(Map.of(FRIEND, "Friend2"), trust.trusted());
	}

	@Test
	void listIsCapped() {
		var trust = new TrustList(OWNER, "Owner");
		for (int i = 0; i < TrustList.MAX_TRUSTED; i++) {
			assertEquals(TrustList.AddResult.ADDED, trust.add(UUID.randomUUID(), "p" + i));
		}
		assertEquals(TrustList.AddResult.FULL, trust.add(FRIEND, "Friend"));
	}

	private record Node(String name, UUID placer, boolean admitted, List<String> links) {
	}

	@Test
	void auditCutsOnlyLinksBetweenStrangersAndMembers() {
		var trust = new TrustList(OWNER, "Owner");
		trust.add(FRIEND, "Friend");
		var nodes = Map.of(
				"base", new Node("base", OWNER, true, List.of("friendCable", "edge", "unknown")),
				"friendCable", new Node("friendCable", FRIEND, false, List.of("base")),
				"unknown", new Node("unknown", null, false, List.of("base")),
				"edge", new Node("edge", STRANGER, false, List.of("base", "deep", "unknown")),
				"deep", new Node("deep", STRANGER, false, List.of("edge")),
				"oldStranger", new Node("oldStranger", STRANGER, true, List.of("base")));
		var audit = new NodeAudit<Node>(trust);
		var out = audit.cuts(nodes.values().stream().sorted((a, b) -> a.name().compareTo(b.name())).toList(),
				node -> new NodeAudit.Facts(node.placer(), node.admitted()),
				node -> node.links().stream().map(nodes::get).toList());
		assertEquals(List.of("edge>base", "edge>unknown"),
				out.stream().map(link -> link.stranger().name() + ">" + link.member().name()).toList());
	}
}
