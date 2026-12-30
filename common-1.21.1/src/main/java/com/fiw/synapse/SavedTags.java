package com.fiw.synapse;

import java.util.Optional;

import com.mojang.serialization.Codec;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;

/** Registry-aware fields in block and part saves. Absent or unreadable fields use the caller's default. */
public final class SavedTags {
	private SavedTags() {
	}

	public static <T> Optional<T> read(CompoundTag tag, HolderLookup.Provider registries, String field, Codec<T> codec) {
		var value = tag.get(field);
		return value == null ? Optional.empty() : codec.parse(registries.createSerializationContext(NbtOps.INSTANCE), value)
				.resultOrPartial(error -> AppliedSynapse.LOGGER.warn("Cannot read {}: {}", field, error));
	}

	public static <T> void write(CompoundTag tag, HolderLookup.Provider registries, String field, Codec<T> codec, T value) {
		if (value != null) {
			tag.put(field, codec.encodeStart(registries.createSerializationContext(NbtOps.INSTANCE), value).getOrThrow());
		}
	}
}
