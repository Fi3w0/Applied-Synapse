package com.fiw.synapse.p2p;

import java.util.List;

import com.fiw.synapse.AppliedSynapse;
import com.fiw.synapse.grid.DeviceList;
import com.fiw.synapse.machine.OpenMenu;
import com.fiw.synapse.machine.PlayerPayload;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.entity.player.Player;

/** Server to client: current list of P2P tunnels on the bound network. */
public record P2PListPayload(int containerId, boolean online, boolean roleEditAvailable, List<P2PEntry> entries)
		implements PlayerPayload, DeviceList<P2PEntry> {

	/** Most rows sent to the screen; the server drops the rest. */
	public static final int MAX_ENTRIES = 512;

	public static final Type<P2PListPayload> TYPE = new Type<>(AppliedSynapse.id("p2p_list"));
	public static final StreamCodec<RegistryFriendlyByteBuf, P2PListPayload> STREAM_CODEC = StreamCodec.composite(
			ByteBufCodecs.VAR_INT, P2PListPayload::containerId,
			ByteBufCodecs.BOOL, P2PListPayload::online,
			ByteBufCodecs.BOOL, P2PListPayload::roleEditAvailable,
			P2PEntry.STREAM_CODEC.apply(ByteBufCodecs.list(MAX_ENTRIES)), P2PListPayload::entries,
			P2PListPayload::new);

	private P2PListPayload sorted() {
		return new P2PListPayload(containerId, online, roleEditAvailable, P2PEntry.sorted(entries));
	}

	/** The rows go in the order of the reader's language, which the server does not know. */
	@Override
	public void apply(Player player) {
		P2PManagerMenu menu = OpenMenu.shown(player, P2PManagerMenu.class, containerId);
		if (menu != null) {
			menu.snapshot().receive(sorted());
		}
	}

	@Override
	public Type<P2PListPayload> type() {
		return TYPE;
	}
}
