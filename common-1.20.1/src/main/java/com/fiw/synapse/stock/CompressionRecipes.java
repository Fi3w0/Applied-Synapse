package com.fiw.synapse.stock;

import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.world.inventory.TransientCraftingContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.item.crafting.RecipeType;

import appeng.api.stacks.AEItemKey;

/** Finds the compressed form of an item: a full 3x3 or 2x2 recipe that can be undone. */
public final class CompressionRecipes {
	private static final int MAX_CACHED = 4096;
	private static final Map<AEItemKey, Optional<DecompressionData>> CACHE = new HashMap<>();
	private static volatile int recipeVersion;
	private static RecipeManager cachedAccess;
	private static int cachedVersion = -1;
	private static final AbstractContainerMenu DUMMY_MENU = new AbstractContainerMenu(null, -1) {
		@Override
		public ItemStack quickMoveStack(Player player, int index) {
			return ItemStack.EMPTY;
		}

		@Override
		public boolean stillValid(Player player) {
			return false;
		}
	};

	private CompressionRecipes() {
	}

	public static void recipesChanged() {
		recipeVersion++;
	}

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

	private static ItemStack craft(ServerLevel level, int side, List<ItemStack> grid) {
		CraftingContainer input = new TransientCraftingContainer(DUMMY_MENU, side, side);
		for (int i = 0; i < grid.size(); i++) {
			input.setItem(i, grid.get(i).copy());
		}
		Optional<CraftingRecipe> recipe = level.getRecipeManager()
				.getRecipeFor(RecipeType.CRAFTING, input, level);
		if (recipe.isEmpty()
				|| !recipe.get().getRemainingItems(input).stream().allMatch(ItemStack::isEmpty)) {
			return ItemStack.EMPTY;
		}
		return recipe.get().assemble(input, level.registryAccess());
	}
}
