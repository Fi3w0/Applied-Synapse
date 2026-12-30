package com.fiw.synapse.security;

import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import com.fiw.synapse.codec.LenientCodecs;
import com.fiw.synapse.codec.SavedKeys;
import com.fiw.synapse.core.security.LogEntry;
import com.fiw.synapse.core.security.TrustList;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import net.minecraft.core.UUIDUtil;
import net.minecraft.network.FriendlyByteBuf;
import com.fiw.synapse.codec.BufCodecs;
import com.fiw.synapse.codec.BufCodec;

import appeng.api.stacks.AEKey;

/** Saved and network forms of the access log and the trust list. */
public final class LogCodecs {
	private static final Codec<LogEntry.Action> ACTION = enumCodec(LogEntry.Action.class);
	private static final Codec<LogEntry.CraftState> STATE = enumCodec(LogEntry.CraftState.class);

	public static final Codec<LogEntry<AEKey>> ENTRY = RecordCodecBuilder.create(i -> i.group(
			Codec.LONG.fieldOf("time").forGetter(LogEntry::time),
			UUIDUtil.CODEC.fieldOf("player").forGetter(LogEntry::player),
			Codec.STRING.fieldOf("name").forGetter(LogEntry::playerName),
			ACTION.fieldOf("action").forGetter(LogEntry::action),
			SavedKeys.KEY.fieldOf("key").forGetter(LogEntry::key),
			Codec.LONG.fieldOf("amount").forGetter(LogEntry::amount),
			STATE.optionalFieldOf("state", LogEntry.CraftState.NONE).forGetter(LogEntry::state),
			UUIDUtil.CODEC.optionalFieldOf("craft").forGetter(entry -> Optional.ofNullable(entry.craftId())))
			.apply(i, (time, player, name, action, key, amount, state, craft) -> new LogEntry<>(time, player, name,
					action, key, amount, state, craft.orElse(null))));

	public static final Codec<List<LogEntry<AEKey>>> ENTRIES = LenientCodecs.list(ENTRY, Integer.MAX_VALUE);

	/** Written field by field: as NBT, a long log or a few items full of data pass vanilla's 2 MiB limit. */
	private static final BufCodec<FriendlyByteBuf, LogEntry<AEKey>> ENTRY_STREAM = BufCodec.of(
			(buf, entry) -> {
				buf.writeLong(entry.time());
				buf.writeUUID(entry.player());
				buf.writeUtf(entry.playerName());
				buf.writeEnum(entry.action());
				BufCodecs.AE_KEY.encode(buf, entry.key());
				buf.writeVarLong(entry.amount());
				buf.writeEnum(entry.state());
				buf.writeNullable(entry.craftId(), FriendlyByteBuf::writeUUID);
			},
			buf -> new LogEntry<>(buf.readLong(), buf.readUUID(), buf.readUtf(),
					buf.readEnum(LogEntry.Action.class), BufCodecs.AE_KEY.decode(buf), buf.readVarLong(),
					buf.readEnum(LogEntry.CraftState.class), buf.readNullable(FriendlyByteBuf::readUUID)));
	public static final BufCodec<FriendlyByteBuf, List<LogEntry<AEKey>>> ENTRIES_STREAM = ENTRY_STREAM
			.apply(BufCodecs.list());

	/** Only the id decides who a player is, so a member without a saved name is kept and shown by id. */
	private record Member(UUID id, String name) {
		static final Codec<Member> CODEC = RecordCodecBuilder.create(i -> i.group(
				UUIDUtil.CODEC.fieldOf("id").forGetter(Member::id),
				Codec.STRING.optionalFieldOf("name").forGetter(member -> Optional.of(member.name())))
				.apply(i, (id, name) -> new Member(id, name.orElseGet(id::toString))));
	}

	/** Fails only without an owner: a station that loads with no trust list guards nothing. */
	public static final Codec<TrustList> TRUST = RecordCodecBuilder.create(i -> i.group(
			Member.CODEC.fieldOf("owner").forGetter(trust -> new Member(trust.owner(), trust.ownerName())),
			LenientCodecs.list(Member.CODEC, TrustList.MAX_TRUSTED).optionalFieldOf("trusted", List.of())
					.forGetter(trust -> trust.trusted().entrySet().stream()
							.map(e -> new Member(e.getKey(), e.getValue())).toList()))
			.apply(i, (owner, trusted) -> {
				TrustList trust = new TrustList(owner.id(), owner.name());
				trusted.forEach(member -> trust.add(member.id(), member.name()));
				return trust;
			}));

	private LogCodecs() {
	}

	private static <E extends Enum<E>> Codec<E> enumCodec(Class<E> type) {
		Map<String, E> byName = new HashMap<>();
		for (E value : type.getEnumConstants()) {
			byName.put(value.name().toLowerCase(Locale.ROOT), value);
		}
		return Codec.STRING.comapFlatMap(
				name -> Optional.ofNullable(byName.get(name)).map(DataResult::success)
						.orElseGet(() -> DataResult.error(() -> "Unknown " + type.getSimpleName() + " " + name)),
				value -> value.name().toLowerCase(Locale.ROOT));
	}
}
