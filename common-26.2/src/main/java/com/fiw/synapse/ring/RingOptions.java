package com.fiw.synapse.ring;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import com.fiw.synapse.codec.LenientCodecs;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/**
 * Settings stored on a ring: function cards switched off, and whether Arrow supply may take
 * tipped arrows.
 */
public record RingOptions(Set<String> disabled, boolean tippedArrows) {
	/** Far more than there are cards; ids of cards this version does not know are kept. */
	private static final int MAX_DISABLED = 64;
	/** Longer than any card id, and short enough to be sent to the client. */
	private static final int MAX_ID = 64;
	public static final RingOptions DEFAULT = new RingOptions(Set.of(), false);
	public static final Codec<RingOptions> CODEC = RecordCodecBuilder.create(instance -> instance.group(
			LenientCodecs.list(LenientCodecs.cutString(MAX_ID), MAX_DISABLED).<Set<String>>xmap(Set::copyOf, List::copyOf)
					.lenientOptionalFieldOf("disabled", Set.of())
					.forGetter(RingOptions::disabled),
			Codec.BOOL.lenientOptionalFieldOf("tipped_arrows", false).forGetter(RingOptions::tippedArrows))
			.apply(instance, RingOptions::new));
	public static final StreamCodec<ByteBuf, RingOptions> STREAM_CODEC = StreamCodec.composite(
			ByteBufCodecs.STRING_UTF8.apply(ByteBufCodecs.list()).map(Set::copyOf, List::copyOf),
			RingOptions::disabled,
			ByteBufCodecs.BOOL, RingOptions::tippedArrows,
			RingOptions::new);

	public boolean enabled(RingCard card) {
		return !disabled.contains(card.id());
	}

	public RingOptions toggle(RingCard card) {
		Set<String> next = new HashSet<>(disabled);
		if (!next.remove(card.id())) {
			next.add(card.id());
		}
		return new RingOptions(Set.copyOf(next), tippedArrows);
	}

	public RingOptions withTippedArrows(boolean allowed) {
		return new RingOptions(disabled, allowed);
	}
}
