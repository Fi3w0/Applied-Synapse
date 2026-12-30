package com.fiw.synapse.security;

import java.util.UUID;

import org.jetbrains.annotations.Nullable;

/** Every AE2 device's node: it keeps the station that admitted it, also over a reload or a change of network. */
public interface MarkedNode {
	@Nullable
	UUID synapse$mark();

	void synapse$mark(UUID station);
}
