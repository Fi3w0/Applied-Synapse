package com.fiw.synapse.terminal;

import java.util.List;

import com.fiw.synapse.AppliedSynapse;
import com.fiw.synapse.grid.DeviceList;
import com.fiw.synapse.machine.OpenMenu;
import com.fiw.synapse.machine.PlayerPayload;

import net.minecraft.network.FriendlyByteBuf;
import com.fiw.synapse.codec.BufCodecs;
import com.fiw.synapse.codec.BufCodec;
import net.minecraft.world.entity.player.Player;

/** Server to client: current snapshot of level emitters visible in an open Emitter Terminal. */
public record EmitterListPayload(int containerId, boolean online, List<EmitterEntry> entries)
		implements PlayerPayload, DeviceList<EmitterEntry> {

	/** Most rows sent to the screen; the server drops the rest. */
	public static final int MAX_ENTRIES = 512;

	public static final Type<EmitterListPayload> TYPE = new Type<>(AppliedSynapse.id("emitter_list"));
	public static final BufCodec<FriendlyByteBuf, EmitterListPayload> STREAM_CODEC = BufCodec.composite(
			BufCodecs.VAR_INT, EmitterListPayload::containerId,
			BufCodecs.BOOL, EmitterListPayload::online,
			EmitterEntry.STREAM_CODEC.apply(BufCodecs.list(MAX_ENTRIES)), EmitterListPayload::entries,
			EmitterListPayload::new);

	private EmitterListPayload sorted() {
		return new EmitterListPayload(containerId, online, EmitterEntry.sorted(entries));
	}

	/** The rows go in the order of the reader's language, which the server does not know. */
	@Override
	public void apply(Player player) {
		EmitterTerminalMenu menu = OpenMenu.shown(player, EmitterTerminalMenu.class, containerId);
		if (menu != null) {
			menu.snapshot().receive(sorted());
		}
	}

	@Override
	public Type<EmitterListPayload> type() {
		return TYPE;
	}
}
