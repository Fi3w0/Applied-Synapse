package com.fiw.synapse.security;

import appeng.api.networking.IGridNode;

/**
 * A link a device keeps to another one far away, such as a Quantum Bridge. Such a device goes on
 * believing in its link after {@link NetworkGuardService} cut it, so it has to be told to link again.
 *
 * @param other     the device at the other end
 * @param reconnect makes the device link to the other end again
 */
public record RemoteLink(IGridNode other, Runnable reconnect) {
}
