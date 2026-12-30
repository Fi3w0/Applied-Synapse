package com.fiw.synapse.codec;

import com.fiw.synapse.AppliedSynapse;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;

import appeng.api.stacks.AEKey;
import appeng.api.stacks.GenericStack;
import appeng.helpers.externalstorage.GenericStackInv;

/**
 * Codecs and tag helpers for AE2 keys and stacks on 1.20.1 (AE2 15 uses CompoundTag serialization).
 */
public final class SavedKeys {
	public static final Codec<AEKey> KEY = CompoundTag.CODEC.comapFlatMap(
			tag -> {
				AEKey key = AEKey.fromTagGeneric(tag);
				return key != null ? DataResult.success(key) : DataResult.error(() -> "Unknown AEKey tag");
			},
			AEKey::toTagGeneric);

	public static final Codec<appeng.api.stacks.AEItemKey> ITEM_KEY = CompoundTag.CODEC.comapFlatMap(
			tag -> {
				// A key with a channel is no bare item: what a lost mod stored would turn into an item of the same name.
				var key = tag.contains("#c") ? null : appeng.api.stacks.AEItemKey.fromTag(tag);
				return key != null ? DataResult.success(key) : DataResult.error(() -> "Unknown AEItemKey tag");
			},
			appeng.api.stacks.AEItemKey::toTag);

	public static final Codec<GenericStack> STACK = CompoundTag.CODEC.comapFlatMap(
			tag -> {
				GenericStack stack = GenericStack.readTag(tag);
				return stack != null ? DataResult.success(stack) : DataResult.error(() -> "Unknown GenericStack tag");
			},
			GenericStack::writeTag);

	private SavedKeys() {
	}

	public static AEKey clean(AEKey key) {
		return key;
	}

	public static GenericStack clean(GenericStack stack) {
		return stack;
	}

	public static void readConfig(GenericStackInv slots, CompoundTag input, String key) {
		var list = input.getList(key, Tag.TAG_COMPOUND);
		for (int i = 0; i < slots.size(); i++) {
			var entry = list.getCompound(i);
			if (entry.isEmpty()) {
				slots.setStack(i, null);
			} else {
				try {
					slots.setStack(i, GenericStack.readTag(entry));
				} catch (RuntimeException e) {
					AppliedSynapse.LOGGER.warn("Cannot read {} slot: {}", key, e.getMessage());
					slots.setStack(i, null);
				}
			}
		}
	}

	public static void clean(GenericStackInv slots) {
	}
}
