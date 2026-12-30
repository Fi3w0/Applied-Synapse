package com.fiw.synapse.stock;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

import appeng.api.stacks.AEItemKey;

/** What one decompression pattern does: 1 {@code compressed} becomes {@code ratio} {@code loose}. */
public record DecompressionData(AEItemKey loose, AEItemKey compressed, int ratio) {
	public static final Codec<DecompressionData> CODEC = RecordCodecBuilder.create(i -> i.group(
			AEItemKey.CODEC.fieldOf("loose").forGetter(DecompressionData::loose),
			AEItemKey.CODEC.fieldOf("compressed").forGetter(DecompressionData::compressed),
			Codec.intRange(2, 9).fieldOf("ratio").forGetter(DecompressionData::ratio))
			.apply(i, DecompressionData::new));
	public static final StreamCodec<RegistryFriendlyByteBuf, DecompressionData> STREAM_CODEC = ByteBufCodecs
			.fromCodecWithRegistries(CODEC);
}
