package com.fiw.synapse.codec;

import java.util.function.BiConsumer;
import java.util.function.Function;

import net.minecraft.resources.ResourceLocation;

/** Loader-neutral packet interface for 1.20.1, matching 1.21's CustomPacketPayload shape. */
public interface SynapsePayload {
	record Type<T extends SynapsePayload>(ResourceLocation id) {
	}

	Type<? extends SynapsePayload> type();

	static <B, T extends SynapsePayload> BufCodec<B, T> codec(BiConsumer<T, B> encoder, Function<B, T> decoder) {
		return BufCodec.ofMember(encoder, decoder);
	}
}
