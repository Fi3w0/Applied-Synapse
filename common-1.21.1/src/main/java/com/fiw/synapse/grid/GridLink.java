package com.fiw.synapse.grid;

import com.fiw.synapse.AppliedSynapse;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;

/** A link to an ME network saved on a held tool: one of its devices, by dimension and block position. */
public record GridLink(ResourceKey<Level> dimension, BlockPos pos) {
	/** A link that leads to no network, for one that cannot be read. */
	public static final GridLink NOWHERE = new GridLink(
			ResourceKey.create(Registries.DIMENSION, AppliedSynapse.id("nowhere")), BlockPos.ZERO);
	public static final Codec<GridLink> CODEC = RecordCodecBuilder.create(instance -> instance.group(
			ResourceKey.codec(Registries.DIMENSION).fieldOf("dimension").forGetter(GridLink::dimension),
			BlockPos.CODEC.fieldOf("pos").forGetter(GridLink::pos))
			.apply(instance, GridLink::new));

	public static final StreamCodec<RegistryFriendlyByteBuf, GridLink> STREAM_CODEC = StreamCodec.composite(
			ResourceKey.streamCodec(Registries.DIMENSION), GridLink::dimension,
			BlockPos.STREAM_CODEC, GridLink::pos,
			GridLink::new);
}
