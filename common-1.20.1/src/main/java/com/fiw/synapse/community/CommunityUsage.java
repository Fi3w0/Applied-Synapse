package com.fiw.synapse.community;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

import com.fiw.synapse.codec.LenientCodecs;
import com.fiw.synapse.codec.SavedKeys;
import com.fiw.synapse.core.Saturated;
import com.fiw.synapse.core.security.DailyLimits;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import net.minecraft.core.UUIDUtil;

import appeng.api.stacks.AEKey;

/** Saved form of what each player took from a Community Terminal today. */
final class CommunityUsage {
	private record Amount(AEKey key, long amount) {
		static final Codec<Amount> CODEC = RecordCodecBuilder.create(i -> i.group(
				SavedKeys.KEY.fieldOf("key").forGetter(Amount::key),
				Codec.LONG.fieldOf("amount").forGetter(Amount::amount))
				.apply(i, Amount::new));
	}

	private record Player(UUID id, long day, long total, List<Amount> amounts) {
		static final Codec<Player> CODEC = RecordCodecBuilder.create(i -> i.group(
				UUIDUtil.CODEC.fieldOf("id").forGetter(Player::id),
				Codec.LONG.fieldOf("day").forGetter(Player::day),
				Codec.LONG.fieldOf("total").forGetter(Player::total),
				LenientCodecs.list(Amount.CODEC, Integer.MAX_VALUE).fieldOf("amounts").forGetter(Player::amounts))
				.apply(i, Player::new));
	}

	static final Codec<Map<UUID, DailyLimits.Usage<AEKey>>> CODEC = LenientCodecs.list(Player.CODEC, Integer.MAX_VALUE).xmap(
			players -> players.stream().collect(Collectors.toMap(Player::id,
					p -> new DailyLimits.Usage<>(p.day(), p.total(),
							p.amounts().stream().collect(Collectors.toMap(Amount::key, Amount::amount, Saturated::add))),
					(a, b) -> b)),
			map -> map.entrySet().stream()
					.map(e -> new Player(e.getKey(), e.getValue().day(), e.getValue().totalUnits(),
							e.getValue().amounts().entrySet().stream()
									.map(a -> new Amount(a.getKey(), a.getValue())).toList()))
					.toList());

	private CommunityUsage() {
	}
}
