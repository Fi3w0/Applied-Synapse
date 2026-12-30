package com.fiw.synapse.stock;

import java.util.Arrays;
import java.util.List;
import java.util.Objects;

import com.fiw.synapse.admin.FeatureToggleManager;

import net.minecraft.server.level.ServerLevel;

import appeng.api.crafting.IPatternDetails;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.AEKey;

/**
 * The compressed form of each rule row and the decompression patterns they give. The recipe
 * search is slow, so a row is looked up again only when its key, the recipes or an admin toggle
 * changed.
 */
final class CompressedForms {
	private final DecompressionData[] forms = new DecompressionData[StockRules.SIZE];
	private final AEKey[] keys = new AEKey[StockRules.SIZE];
	private Object recipes;
	private int toggles;
	private int recipeVersion;
	private long refreshes;
	private List<IPatternDetails> patterns = List.of();

	/** The compressed form found for a row, or null when the item has none. */
	DecompressionData get(int row) {
		return forms[row];
	}

	/** How often rows were looked up again, for tests. */
	long refreshCount() {
		return refreshes;
	}

	/** The first row with this form, or -1. */
	int rowOf(DecompressionData data) {
		return Arrays.asList(forms).indexOf(data);
	}

	List<IPatternDetails> patterns() {
		return patterns;
	}

	/** Brings the rows up to date. True when the patterns are different now. */
	boolean refresh(ServerLevel level, StockRules rules) {
		Object recipesNow = level.getRecipeManager();
		int togglesNow = FeatureToggleManager.version();
		int versionNow = CompressionRecipes.version();
		boolean all = recipesNow != recipes || togglesNow != toggles || versionNow != recipeVersion;
		recipes = recipesNow;
		toggles = togglesNow;
		recipeVersion = versionNow;
		boolean changed = false;
		for (int row = 0; row < StockRules.SIZE; row++) {
			AEKey key = rules.key(row);
			if (!all && Objects.equals(key, keys[row])) {
				continue;
			}
			changed = true;
			keys[row] = key;
			forms[row] = key instanceof AEItemKey item ? CompressionRecipes.find(level, item).orElse(null) : null;
		}
		if (!changed) {
			return false;
		}
		refreshes++;
		List<IPatternDetails> found = Arrays.stream(forms)
				.filter(Objects::nonNull)
				.<IPatternDetails>map(DecompressionPattern::of)
				.toList();
		if (found.equals(patterns)) {
			return false;
		}
		patterns = found;
		return true;
	}
}
