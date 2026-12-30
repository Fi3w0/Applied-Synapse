package com.fiw.synapse.stock;

import java.util.List;
import java.util.Objects;

import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

import appeng.api.crafting.IPatternDetails;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.AEKey;
import appeng.api.stacks.GenericStack;

/**
 * The crafting pattern a Stock Keeper publishes. Crafting CPUs save it as its definition
 * item and decode it again after a reload, so equality follows the definition.
 */
public final class DecompressionPattern implements IPatternDetails {
	private final AEItemKey definition;
	private final DecompressionData data;
	private final IInput[] inputs;

	/** Decodes a definition item. Throws if it carries no data. */
	public DecompressionPattern(AEItemKey definition) {
		this.definition = definition;
		this.data = Objects.requireNonNull(definition.get(StockContent.patternData.get()), "no pattern data");
		this.inputs = new IInput[] { new Input(data.compressed()) };
	}

	public static DecompressionPattern of(DecompressionData data) {
		ItemStack stack = new ItemStack(StockContent.patternItem.get());
		stack.set(StockContent.patternData.get(), data);
		return new DecompressionPattern(AEItemKey.of(stack));
	}

	public DecompressionData data() {
		return data;
	}

	@Override
	public AEItemKey getDefinition() {
		return definition;
	}

	@Override
	public IInput[] getInputs() {
		return inputs;
	}

	@Override
	public List<GenericStack> getOutputs() {
		return List.of(new GenericStack(data.loose(), data.ratio()));
	}

	/** Only the Stock Keeper itself performs this pattern. */
	@Override
	public boolean supportsPushInputsToExternalInventory() {
		return false;
	}

	@Override
	public boolean equals(Object other) {
		return other instanceof DecompressionPattern pattern && definition.equals(pattern.definition);
	}

	@Override
	public int hashCode() {
		return definition.hashCode();
	}

	private record Input(AEItemKey key) implements IInput {
		@Override
		public GenericStack[] getPossibleInputs() {
			return new GenericStack[] { new GenericStack(key, 1) };
		}

		@Override
		public long getMultiplier() {
			return 1;
		}

		@Override
		public boolean isValid(AEKey input, Level level) {
			return key.equals(input);
		}

		@Override
		public AEKey getRemainingKey(AEKey template) {
			return null;
		}
	}
}
