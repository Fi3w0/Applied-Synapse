package com.fiw.synapse.ring;

import com.fiw.synapse.codec.LenientCodecs;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import io.netty.buffer.ByteBuf;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/** A saved place, stored on the ring and shown on the HUD. */
public record Waypoint(String name, GlobalPos pos) {
	public static final int MAX_NAME = 24;
	/** Waypoints one ring holds. */
	public static final int MAX = 16;
	public static final Codec<Waypoint> CODEC = RecordCodecBuilder.create(instance -> instance.group(
			LenientCodecs.cutString(MAX_NAME).fieldOf("name").forGetter(Waypoint::name),
			GlobalPos.CODEC.fieldOf("pos").forGetter(Waypoint::pos))
			.apply(instance, Waypoint::new));
	public static final StreamCodec<ByteBuf, Waypoint> STREAM_CODEC = StreamCodec.composite(
			ByteBufCodecs.stringUtf8(MAX_NAME), Waypoint::name,
			GlobalPos.STREAM_CODEC, Waypoint::pos,
			Waypoint::new);
}
