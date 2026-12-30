package com.fiw.synapse.grid;

import com.fiw.synapse.codec.BufCodecs;

import com.fiw.synapse.AppliedSynapse;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import com.fiw.synapse.codec.BufCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;

/** A link to an ME network saved on a held tool: one of its devices, by dimension and block position. */
public record GridLink(ResourceKey<Level> dimension, BlockPos pos) {
	/** A link that leads to no network, for one that cannot be read. */
	public static final GridLink NOWHERE = new GridLink(
			ResourceKey.create(Registry.DIMENSION_REGISTRY, AppliedSynapse.id("nowhere")), BlockPos.ZERO);
	public static final Codec<GridLink> CODEC = RecordCodecBuilder.create(instance -> instance.group(
			ResourceKey.codec(Registry.DIMENSION_REGISTRY).fieldOf("dimension").forGetter(GridLink::dimension),
			BlockPos.CODEC.fieldOf("pos").forGetter(GridLink::pos))
			.apply(instance, GridLink::new));

	public static final BufCodec<FriendlyByteBuf, GridLink> STREAM_CODEC = BufCodec.composite(
			BufCodecs.DIMENSION, GridLink::dimension,
			BufCodecs.BLOCK_POS, GridLink::pos,
			GridLink::new);
}
