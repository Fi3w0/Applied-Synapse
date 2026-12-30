package com.fiw.synapse.security;

import java.util.List;
import java.util.UUID;

import com.fiw.synapse.core.security.LogEntry;

import net.minecraft.core.UUIDUtil;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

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
		static final StreamCodec<RegistryFriendlyByteBuf, Member> STREAM_CODEC = StreamCodec.composite(
				UUIDUtil.STREAM_CODEC, Member::id,
				ByteBufCodecs.STRING_UTF8, Member::name,
				Member::new);
	}

	private static final StreamCodec<RegistryFriendlyByteBuf, SecurityStationBlockEntity.Status> STATUS = ByteBufCodecs.VAR_INT
			.map(i -> SecurityStationBlockEntity.Status.values()[Math.clamp(i, 0,
					SecurityStationBlockEntity.Status.values().length - 1)], Enum::ordinal)
			.cast();

	public static final StreamCodec<RegistryFriendlyByteBuf, StationView> STREAM_CODEC = StreamCodec.composite(
			STATUS, StationView::status,
			ByteBufCodecs.BOOL, StationView::lockdown,
			ByteBufCodecs.STRING_UTF8, StationView::owner,
			Member.STREAM_CODEC.apply(ByteBufCodecs.list()), StationView::trusted,
			Member.STREAM_CODEC.apply(ByteBufCodecs.list()), StationView::online,
			LogCodecs.ENTRIES_STREAM, StationView::log,
			StationView::new);
}
