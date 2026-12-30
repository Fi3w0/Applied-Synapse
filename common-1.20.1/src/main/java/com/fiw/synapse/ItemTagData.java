package com.fiw.synapse;

import org.jetbrains.annotations.Nullable;

import com.mojang.serialization.Codec;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;

/**
 * Typed item NBT entry for 1.20.1, matching the 1.21+ data component keys. Stored under
 * {@code applied_synapse:<key>} in the stack tag, cleaning empty root tags on removal so
 * item stacking and equality match data components.
 */
public final class ItemTagData<T> {
	private final String nbtKey;
	private final Codec<T> codec;

	public ItemTagData(String key, Codec<T> codec) {
		this.nbtKey = AppliedSynapse.MOD_ID + ":" + key;
		this.codec = codec;
	}

	public static <T> ItemTagData<T> lenient(String key, Codec<T> codec, T fallback) {
		return new ItemTagData<>(key, com.fiw.synapse.codec.LenientCodecs.orElse(codec, fallback,
				error -> AppliedSynapse.LOGGER.warn("Cannot read {} ({}): {}", key, fallback, error)));
	}

	public String nbtKey() {
		return nbtKey;
	}

	public Codec<T> codec() {
		return codec;
	}

	public boolean has(ItemStack stack) {
		CompoundTag tag = stack.getTag();
		return tag != null && tag.contains(nbtKey);
	}

	@Nullable
	public T get(ItemStack stack) {
		CompoundTag tag = stack.getTag();
		if (tag == null || !tag.contains(nbtKey)) {
			return null;
		}
		return SavedTags.read(tag, nbtKey, codec).orElse(null);
	}

	public T getOrDefault(ItemStack stack, T fallback) {
		T value = get(stack);
		return value != null ? value : fallback;
	}

	public void set(ItemStack stack, @Nullable T value) {
		if (value == null) {
			remove(stack);
			return;
		}
		SavedTags.write(stack.getOrCreateTag(), nbtKey, codec, value);
	}

	public void remove(ItemStack stack) {
		CompoundTag tag = stack.getTag();
		if (tag != null) {
			tag.remove(nbtKey);
			if (tag.isEmpty()) {
				stack.setTag(null);
			}
		}
	}

	public void writeTo(CompoundTag tag, @Nullable T value) {
		if (value != null) {
			SavedTags.write(tag, nbtKey, codec, value);
		} else {
			tag.remove(nbtKey);
		}
	}

	@Nullable
	public T readFrom(CompoundTag tag) {
		return tag != null && tag.contains(nbtKey) ? SavedTags.read(tag, nbtKey, codec).orElse(null) : null;
	}
}
