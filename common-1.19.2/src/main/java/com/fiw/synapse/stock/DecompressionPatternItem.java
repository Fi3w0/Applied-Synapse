package com.fiw.synapse.stock;

import org.jetbrains.annotations.Nullable;

import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

import appeng.api.crafting.IPatternDetails;
import appeng.api.stacks.AEItemKey;
import appeng.crafting.pattern.EncodedPatternItem;

/** Internal encoded pattern item backing {@link DecompressionPattern} on AE2 15. */
public final class DecompressionPatternItem extends EncodedPatternItem {
	public DecompressionPatternItem(Properties properties) {
		super(properties);
	}

	@Override
	@Nullable
	public IPatternDetails decode(ItemStack stack, Level level, boolean tryRecovery) {
		AEItemKey key = AEItemKey.of(stack);
		return key != null ? decode(key, level) : null;
	}

	@Override
	@Nullable
	public IPatternDetails decode(AEItemKey what, Level level) {
		if (StockContent.patternData.readFrom(what.getTag()) == null) {
			return null;
		}
		return new DecompressionPattern(what);
	}
}
