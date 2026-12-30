package com.fiw.synapse.codec;

import com.fiw.synapse.AppliedSynapse;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import com.mojang.serialization.Codec;

import appeng.api.ids.AEComponents;
import appeng.api.stacks.AEFluidKey;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.AEKey;
import appeng.api.stacks.GenericStack;
import appeng.core.definitions.AEItems;
import appeng.helpers.externalstorage.GenericStackInv;

/**
 * Items and fluids as they are read from a save. AE2 keeps an item of a mod that is gone as "missing content" and
 * writes its old data back, but leaves its own notes beside it. Once the mod is back they are on the item, which
 * then neither stacks with nor matches a plain one. Here they are taken off again.
 */
public final class SavedKeys {
	/** AE2's {@link AEKey#CODEC}, saved the same way. */
	public static final Codec<AEKey> KEY = AEKey.CODEC.xmap(SavedKeys::clean, key -> key);
	/** AE2's {@link GenericStack#CODEC}, saved the same way. */
	public static final Codec<GenericStack> STACK = GenericStack.CODEC.xmap(SavedKeys::clean, stack -> stack);

	private SavedKeys() {
	}

	public static AEKey clean(AEKey key) {
		if (!key.hasComponents() || AEItems.MISSING_CONTENT.is(key) || !hasNotes(key)) {
			return key;
		}
		if (key instanceof AEItemKey item) {
			var stack = item.toStack();
			stack.remove(AEComponents.MISSING_CONTENT_AEKEY_DATA);
			stack.remove(AEComponents.MISSING_CONTENT_ERROR);
			return AEItemKey.of(stack);
		}
		if (key instanceof AEFluidKey fluid) {
			var stack = fluid.toStack(1);
			stack.remove(AEComponents.MISSING_CONTENT_AEKEY_DATA);
			stack.remove(AEComponents.MISSING_CONTENT_ERROR);
			return AEFluidKey.of(stack);
		}
		return key;
	}

	private static boolean hasNotes(AEKey key) {
		return key.get(AEComponents.MISSING_CONTENT_AEKEY_DATA) != null
				|| key.get(AEComponents.MISSING_CONTENT_ERROR) != null;
	}

	public static GenericStack clean(GenericStack stack) {
		AEKey key = clean(stack.what());
		return key == stack.what() ? stack : new GenericStack(key, stack.amount());
	}

	/** AE2 19's readTag throws on decode errors without a partial result. Recover each filter slot separately. */
	public static void readConfig(GenericStackInv slots, CompoundTag input, String key, HolderLookup.Provider registries) {
		var list = input.getList(key, Tag.TAG_COMPOUND);
		var ops = registries.createSerializationContext(NbtOps.INSTANCE);
		for (int i = 0; i < slots.size(); i++) {
			var entry = list.getCompound(i);
			slots.setStack(i, entry.isEmpty() ? null : STACK.parse(ops, entry)
					.resultOrPartial(error -> AppliedSynapse.LOGGER.warn("Cannot read {} slot: {}", key, error))
					.orElse(null));
		}
	}

	/** For the slots AE2 reads by itself. */
	public static void clean(GenericStackInv slots) {
		for (int slot = 0; slot < slots.size(); slot++) {
			GenericStack stack = slots.getStack(slot);
			if (stack != null && clean(stack) != stack) {
				slots.setStack(slot, clean(stack));
			}
		}
	}
}
