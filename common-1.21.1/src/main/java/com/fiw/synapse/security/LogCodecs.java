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
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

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

	public static final Codec<List<LogEntry<AEKey>>> ENTRIES = ENTRY.listOf();

	/** Written field by field: as NBT, a long log or a few items full of data pass vanilla's 2 MiB limit. */
	private static final StreamCodec<RegistryFriendlyByteBuf, LogEntry<AEKey>> ENTRY_STREAM = StreamCodec.of(
			(buf, entry) -> {
				buf.writeLong(entry.time());
				buf.writeUUID(entry.player());
				buf.writeUtf(entry.playerName());
				buf.writeEnum(entry.action());
				AEKey.STREAM_CODEC.encode(buf, entry.key());
				buf.writeVarLong(entry.amount());
				buf.writeEnum(entry.state());
				buf.writeNullable(entry.craftId(), UUIDUtil.STREAM_CODEC);
			},
			buf -> new LogEntry<>(buf.readLong(), buf.readUUID(), buf.readUtf(),
					buf.readEnum(LogEntry.Action.class), AEKey.STREAM_CODEC.decode(buf), buf.readVarLong(),
					buf.readEnum(LogEntry.CraftState.class), buf.readNullable(UUIDUtil.STREAM_CODEC)));
	public static final StreamCodec<RegistryFriendlyByteBuf, List<LogEntry<AEKey>>> ENTRIES_STREAM = ENTRY_STREAM
			.apply(ByteBufCodecs.list());

	/** Only the id decides who a player is, so a member without a saved name is kept and shown by id. */
	private record Member(UUID id, String name) {
		static final Codec<Member> CODEC = RecordCodecBuilder.create(i -> i.group(
				UUIDUtil.CODEC.fieldOf("id").forGetter(Member::id),
				Codec.STRING.lenientOptionalFieldOf("name").forGetter(member -> Optional.of(member.name())))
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
