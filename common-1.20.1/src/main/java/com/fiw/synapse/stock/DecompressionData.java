package com.fiw.synapse.stock;

import com.fiw.synapse.codec.BufCodec;
import com.fiw.synapse.codec.BufCodecs;
import com.fiw.synapse.codec.SavedKeys;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import net.minecraft.network.FriendlyByteBuf;

import appeng.api.stacks.AEItemKey;

/** What one decompression pattern does: 1 {@code compressed} becomes {@code ratio} {@code loose}. */
public record DecompressionData(AEItemKey loose, AEItemKey compressed, int ratio) {
	public static final Codec<DecompressionData> CODEC = RecordCodecBuilder.create(i -> i.group(
			SavedKeys.ITEM_KEY.fieldOf("loose").forGetter(DecompressionData::loose),
			SavedKeys.ITEM_KEY.fieldOf("compressed").forGetter(DecompressionData::compressed),
			Codec.intRange(2, 9).fieldOf("ratio").forGetter(DecompressionData::ratio))
			.apply(i, DecompressionData::new));
	public static final BufCodec<FriendlyByteBuf, DecompressionData> STREAM_CODEC = BufCodecs
			.fromCodecWithRegistries(CODEC);
}
