package com.fiw.synapse;

import java.util.Optional;

import org.jetbrains.annotations.Nullable;

import com.mojang.serialization.Codec;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;

/** Saved fields in block, part and item NBT. Absent or unreadable fields use the caller's default. */
public final class SavedTags {
	private SavedTags() {
	}

	public static <T> Optional<T> read(CompoundTag tag, String field, Codec<T> codec) {
		var value = tag.get(field);
		return value == null ? Optional.empty() : codec.parse(NbtOps.INSTANCE, value)
				.resultOrPartial(error -> AppliedSynapse.LOGGER.warn("Cannot read {}: {}", field, error));
	}

	/** A name or message kept as text. Null for none and for one that cannot be read. */
	@Nullable
	public static Component readText(CompoundTag tag, String field) {
		if (!tag.contains(field, Tag.TAG_STRING)) {
			return null;
		}
		try {
			return Component.Serializer.fromJson(tag.getString(field));
		} catch (RuntimeException e) {
			AppliedSynapse.LOGGER.warn("Cannot read {}: {}", field, e.getMessage());
			return null;
		}
	}

	public static <T> void write(CompoundTag tag, String field, Codec<T> codec, T value) {
		if (value != null) {
			codec.encodeStart(NbtOps.INSTANCE, value)
					.resultOrPartial(error -> AppliedSynapse.LOGGER.warn("Cannot write {}: {}", field, error))
					.ifPresent(encoded -> tag.put(field, encoded));
		}
	}
}
