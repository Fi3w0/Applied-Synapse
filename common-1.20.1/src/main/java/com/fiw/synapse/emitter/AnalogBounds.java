package com.fiw.synapse.emitter;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import io.netty.buffer.ByteBuf;
import com.fiw.synapse.codec.BufCodecs;
import com.fiw.synapse.codec.BufCodec;

/** The two bounds of an Analog Level Emitter, as a Memory Card carries them. */
public record AnalogBounds(long lower, long upper) {
	public static final Codec<AnalogBounds> CODEC = RecordCodecBuilder.create(instance -> instance.group(
			Codec.LONG.fieldOf("lower").forGetter(AnalogBounds::lower),
			Codec.LONG.fieldOf("upper").forGetter(AnalogBounds::upper))
			.apply(instance, AnalogBounds::new));
	public static final BufCodec<ByteBuf, AnalogBounds> STREAM_CODEC = BufCodec.composite(
			BufCodecs.VAR_LONG, AnalogBounds::lower,
			BufCodecs.VAR_LONG, AnalogBounds::upper,
			AnalogBounds::new);
}
