package com.fiw.synapse.codec;

import io.netty.buffer.ByteBuf;
import io.netty.handler.codec.DecoderException;

import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/** Sends enum values by their place in the enum. */
public final class EnumCodecs {
	private EnumCodecs() {
	}

	/** An unknown number, which only a broken or forged packet holds, fails the whole packet. */
	public static <E extends Enum<E>> StreamCodec<ByteBuf, E> of(Class<E> type) {
		E[] values = type.getEnumConstants();
		return ByteBufCodecs.idMapper(id -> {
			if (id < 0 || id >= values.length) {
				throw new DecoderException("No " + type.getSimpleName() + " number " + id);
			}
			return values[id];
		}, Enum::ordinal);
	}
}
