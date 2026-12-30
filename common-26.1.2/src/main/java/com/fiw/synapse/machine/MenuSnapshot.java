package com.fiw.synapse.machine;

import java.util.function.Supplier;

import net.minecraft.network.protocol.common.ClientboundCustomPayloadPacket;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;

/**
 * What a screen shows of its machine, too big for AE2's synced fields: the server makes it anew
 * every few ticks and sends it when it opens and when it changed. Both sides read the latest one
 * here. The packet is a record, so two with the same content are equal.
 */
public final class MenuSnapshot<P extends CustomPacketPayload> {
	private final Player viewer;
	private final int interval;
	private final Supplier<P> source;
	private P latest;
	private boolean sent;
	private int ticks;

	public MenuSnapshot(Player viewer, int interval, P empty, Supplier<P> source) {
		this.viewer = viewer;
		this.interval = interval;
		this.source = source;
		this.latest = empty;
	}

	public P get() {
		return latest;
	}

	/** Client side: the packet from the server. */
	public void receive(P snapshot) {
		latest = snapshot;
	}

	/** Server side, once a tick. */
	public void tick() {
		if (!sent || ++ticks >= interval) {
			look();
		}
	}

	/**
	 * Server side: looks at the machine at the end of this tick, after an edit or when the player
	 * asks. A look walks the whole network, so a flood of packets still gets one look a tick.
	 */
	public void refresh() {
		ticks = interval;
	}

	private void look() {
		if (viewer.level().isClientSide()) {
			return;
		}
		ticks = 0;
		P now = source.get();
		boolean changed = !sent || !now.equals(latest);
		latest = now;
		if (changed && viewer instanceof ServerPlayer player) {
			sent = true;
			player.connection.send(new ClientboundCustomPayloadPacket(now));
		}
	}
}
