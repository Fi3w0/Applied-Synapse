package com.fiw.synapse.security;

import java.util.List;
import java.util.UUID;

import com.fiw.synapse.core.security.LogEntry;

import net.minecraft.core.UUIDUtil;
import net.minecraft.network.FriendlyByteBuf;
import com.fiw.synapse.codec.BufCodecs;
import com.fiw.synapse.codec.BufCodec;

import appeng.api.stacks.AEKey;

/** What the Security Station screen shows, sent from the server whenever it changes. */
public record StationView(SecurityStationBlockEntity.Status status, boolean lockdown, String owner, List<Member> trusted,
		List<Member> online, List<LogEntry<AEKey>> log) {
	public static final StationView EMPTY = new StationView(SecurityStationBlockEntity.Status.OFFLINE, false, "",
			List.of(), List.of(), List.of());

	StationView withLog(List<LogEntry<AEKey>> lines) {
		return new StationView(status, lockdown, owner, trusted, online, lines);
	}

	public record Member(UUID id, String name) {
		static final BufCodec<FriendlyByteBuf, Member> STREAM_CODEC = BufCodec.composite(
				BufCodecs.UUID, Member::id,
				BufCodecs.STRING_UTF8, Member::name,
				Member::new);
	}

	private static final BufCodec<FriendlyByteBuf, SecurityStationBlockEntity.Status> STATUS = BufCodecs.VAR_INT
			.map(i -> SecurityStationBlockEntity.Status.values()[com.fiw.synapse.Numbers.clamp(i, 0,
					SecurityStationBlockEntity.Status.values().length - 1)], Enum::ordinal)
			.cast();

	public static final BufCodec<FriendlyByteBuf, StationView> STREAM_CODEC = BufCodec.composite(
			STATUS, StationView::status,
			BufCodecs.BOOL, StationView::lockdown,
			BufCodecs.STRING_UTF8, StationView::owner,
			Member.STREAM_CODEC.apply(BufCodecs.list()), StationView::trusted,
			Member.STREAM_CODEC.apply(BufCodecs.list()), StationView::online,
			LogCodecs.ENTRIES_STREAM, StationView::log,
			StationView::new);
}
