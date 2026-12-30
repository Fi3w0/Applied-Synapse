package com.fiw.synapse.encrypted;

import java.util.Optional;
import java.util.UUID;

import com.fiw.synapse.codec.LenientCodecs;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import net.minecraft.core.UUIDUtil;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.Util;

/**
 * The player an Encrypted Storage Cell belongs to: the owner of the first guarded network it was
 * used on. Only the id decides; without a saved name the id is shown.
 */
public record CellOwner(UUID id, String name) {
	/** Player names have 16 characters, an id shown for one 36. A text over 32767 cannot be sent to the client. */
	private static final int MAX_NAME = 64;
	/** Nobody: without a readable owner the cell stays locked and keeps its items. */
	public static final CellOwner UNREADABLE = new CellOwner(Util.NIL_UUID, "?");
	public static final Codec<CellOwner> CODEC = RecordCodecBuilder.create(i -> i.group(
			UUIDUtil.CODEC.fieldOf("id").forGetter(CellOwner::id),
			LenientCodecs.cutString(MAX_NAME).lenientOptionalFieldOf("name").forGetter(owner -> Optional.of(owner.name())))
			.apply(i, (id, name) -> new CellOwner(id, name.orElseGet(id::toString))));
	public static final StreamCodec<RegistryFriendlyByteBuf, CellOwner> STREAM_CODEC = StreamCodec.composite(
			UUIDUtil.STREAM_CODEC, CellOwner::id,
			ByteBufCodecs.STRING_UTF8, CellOwner::name,
			CellOwner::new);
}
