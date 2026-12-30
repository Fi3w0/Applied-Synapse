package com.fiw.synapse.stock;

import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeType;

import appeng.api.stacks.AEItemKey;

/** Finds the compressed form of an item: a full 3x3 or 2x2 recipe that can be undone. */
public final class CompressionRecipes {
	private static final int MAX_CACHED = 4096;
	private static final Map<AEItemKey, Optional<DecompressionData>> CACHE = new HashMap<>();
	private static volatile int recipeVersion;
	private static RecipeManager cachedAccess;
	private static int cachedVersion = -1;

	private CompressionRecipes() {
	}

	/** Recipes or tags were reloaded: drop cached compression pairs. */
	public static void recipesChanged() {
		recipeVersion++;
	}

	/** Current recipe reload epoch, so keepers know when to refresh their forms. */
	public static int version() {
		return recipeVersion;
	}

	public static Optional<DecompressionData> find(ServerLevel level, AEItemKey loose) {
		RecipeManager access = level.getRecipeManager();
		int version = recipeVersion;
		if (cachedAccess != access || cachedVersion != version) {
			CACHE.clear();
			cachedAccess = access;
			cachedVersion = version;
		}
		Optional<DecompressionData> known = CACHE.get(loose);
		if (known != null) {
			return known;
		}
		Optional<DecompressionData> found = lookup(level, loose);
		if (CACHE.size() >= MAX_CACHED) {
			CACHE.clear();
		}
		CACHE.put(loose, found);
		return found;
	}

	private static Optional<DecompressionData> lookup(ServerLevel level, AEItemKey loose) {
		for (int side = 3; side >= 2; side--) {
			int ratio = side * side;
			ItemStack compressed = craft(level, side, Collections.nCopies(ratio, loose.toStack()));
			if (compressed.getCount() != 1) {
				continue;
			}
			AEItemKey key = AEItemKey.of(compressed);
			ItemStack back = craft(level, 1, List.of(compressed));
			if (back.getCount() == ratio && loose.matches(back)) {
				return Optional.of(new DecompressionData(loose, key, ratio));
			}
		}
		return Optional.empty();
	}

	/** The result of a square grid, or empty when nothing matches or something is left over. */
	private static ItemStack craft(ServerLevel level, int side, List<ItemStack> grid) {
		CraftingInput input = CraftingInput.of(side, side, grid);
		Optional<RecipeHolder<CraftingRecipe>> recipe = level.getRecipeManager()
				.getRecipeFor(RecipeType.CRAFTING, input, level);
		if (recipe.isEmpty()
				|| !recipe.get().value().getRemainingItems(input).stream().allMatch(ItemStack::isEmpty)) {
			return ItemStack.EMPTY;
		}
		return recipe.get().value().assemble(input, level.registryAccess());
	}
}
