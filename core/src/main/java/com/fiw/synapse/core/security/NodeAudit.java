package com.fiw.synapse.core.security;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import java.util.function.Function;

/**
 * Decides which links to cut on a guarded network. A device is a member when it was there when
 * the Security Station started guarding, when a trusted player placed it, or when nobody is
 * known to have placed it. Every link between a member and any other device is cut, which
 * splits the stranger's devices off into a network of their own. Nothing is broken.
 *
 * @param <N> a device (a grid node)
 */
public final class NodeAudit<N> {
	/** What the audit needs to know about one device. */
	public record Facts(UUID placer, boolean admitted) {
	}

	/** A link to cut: a stranger's device and the member it touches. */
	public record Link<N>(N stranger, N member) {
	}

	private final TrustList trust;

	public NodeAudit(TrustList trust) {
		this.trust = trust;
	}

	public boolean isMember(Facts facts) {
		return facts.admitted() || facts.placer() == null || trust.isTrusted(facts.placer());
	}

	/**
	 * @param nodes      every device on the network
	 * @param facts      placer and admission of a device
	 * @param neighbours the devices a device connects to
	 * @return the links to cut, in the order of the nodes given
	 */
	public List<Link<N>> cuts(Collection<N> nodes, Function<N, Facts> facts, Function<N, Iterable<N>> neighbours) {
		List<Link<N>> out = new ArrayList<>();
		for (N node : nodes) {
			if (isMember(facts.apply(node))) {
				continue;
			}
			for (N other : neighbours.apply(node)) {
				if (isMember(facts.apply(other))) {
					out.add(new Link<>(node, other));
				}
			}
		}
		return out;
	}
}
