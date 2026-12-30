package com.fiw.synapse.ring;

import com.fiw.synapse.codec.LenientCodecs;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.core.GlobalPos;
import com.fiw.synapse.codec.BufCodecs;
import com.fiw.synapse.codec.BufCodec;

/** A saved place, stored on the ring and shown on the HUD. */
public record Waypoint(String name, GlobalPos pos) {
	public static final int MAX_NAME = 24;
	/** Waypoints one ring holds. */
	public static final int MAX = 16;
	public static final Codec<Waypoint> CODEC = RecordCodecBuilder.create(instance -> instance.group(
			LenientCodecs.cutString(MAX_NAME).fieldOf("name").forGetter(Waypoint::name),
			GlobalPos.CODEC.fieldOf("pos").forGetter(Waypoint::pos))
			.apply(instance, Waypoint::new));
	public static final BufCodec<FriendlyByteBuf, Waypoint> STREAM_CODEC = BufCodec.composite(
			BufCodecs.stringUtf8(MAX_NAME), Waypoint::name,
			BufCodecs.GLOBAL_POS, Waypoint::pos,
			Waypoint::new);
}
