package com.fiw.synapse.ring;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/**
 * What other players see of a ring: whether it is worn, and the game time a card last fired,
 * which lights the ring's lines up for a moment.
 */
public record RingLookData(boolean worn, long pulse) {
	public static final RingLookData NONE = new RingLookData(false, Long.MIN_VALUE);
	public static final StreamCodec<ByteBuf, RingLookData> STREAM_CODEC = StreamCodec.composite(
			ByteBufCodecs.BOOL, RingLookData::worn,
			ByteBufCodecs.VAR_LONG, RingLookData::pulse,
			RingLookData::new);

	/** True while the fluix band glows after a card fired; guards against signed overflow on {@link #NONE}. */
	public boolean isLit(long gameTime, long pulseTicks) {
		return worn && pulse != Long.MIN_VALUE && gameTime >= pulse && gameTime - pulse < pulseTicks;
	}
}
