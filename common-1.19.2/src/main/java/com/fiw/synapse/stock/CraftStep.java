package com.fiw.synapse.stock;

import java.util.ArrayList;
import java.util.List;
import java.util.function.ToLongFunction;

import org.jetbrains.annotations.Nullable;

import net.minecraft.world.level.Level;

import appeng.api.crafting.IPatternDetails;
import appeng.api.stacks.AEKey;
import appeng.api.stacks.GenericStack;
import appeng.api.stacks.KeyCounter;
import appeng.blockentity.crafting.IMolecularAssemblerSupportedPattern;

/**
 * One craft of the built-in crafter: what it uses, what comes out and whether the result is
 * held in the block (compressed forms) or sent to the network.
 */
record CraftStep(List<StoredContents.Entry> inputs, List<StoredContents.Entry> outputs, boolean keep) {
	static CraftStep compress(DecompressionData form) {
		return new CraftStep(List.of(new StoredContents.Entry(form.loose(), form.ratio())),
				List.of(new StoredContents.Entry(form.compressed(), 1)), true);
	}

	static CraftStep uncompress(DecompressionData form) {
		return new CraftStep(List.of(new StoredContents.Entry(form.compressed(), 1)),
				List.of(new StoredContents.Entry(form.loose(), form.ratio())), false);
	}

	/**
	 * One run of a crafting, smithing or stonecutting pattern of the network: the encoded ingredients
	 * first, then the substitutes the pattern allows. Null when some are short, and for processing
	 * patterns, which need a machine.
	 *
	 * @param available how much of an ingredient can be taken
	 */
	@Nullable
	static CraftStep of(IPatternDetails pattern, Level level, ToLongFunction<AEKey> available) {
		if (!(pattern instanceof IMolecularAssemblerSupportedPattern)) {
			return null;
		}
		KeyCounter used = new KeyCounter();
		List<StoredContents.Entry> outputs = new ArrayList<>();
		for (IPatternDetails.IInput input : pattern.getInputs()) {
			long missing = input.getMultiplier();
			for (GenericStack choice : input.getPossibleInputs()) {
				if (missing <= 0) {
					break;
				}
				AEKey key = choice.what();
				if (!input.isValid(key, level)) {
					continue;
				}
				long left = available.applyAsLong(key) - used.get(key);
				long count = com.fiw.synapse.Numbers.clamp(left / Math.max(1, choice.amount()), 0, missing);
				if (count == 0) {
					continue;
				}
				missing -= count;
				used.add(key, count * choice.amount());
				AEKey remaining = input.getRemainingKey(key);
				if (remaining != null) {
					outputs.add(new StoredContents.Entry(remaining, count));
				}
			}
			if (missing > 0) {
				return null;
			}
		}
		for (GenericStack output : pattern.getOutputs()) {
			outputs.add(new StoredContents.Entry(output.what(), output.amount()));
		}
		List<StoredContents.Entry> inputs = new ArrayList<>();
		used.forEach(entry -> inputs.add(new StoredContents.Entry(entry.getKey(), entry.getLongValue())));
		return new CraftStep(inputs, outputs, false);
	}

	/** Items (or buckets) used, which the energy cost counts. */
	long units() {
		return inputs.stream()
				.mapToLong(entry -> Math.max(1, entry.amount() / entry.key().getAmountPerUnit()))
				.sum();
	}
}
