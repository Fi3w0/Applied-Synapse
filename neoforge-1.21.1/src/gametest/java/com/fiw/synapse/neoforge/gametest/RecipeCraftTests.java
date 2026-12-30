package com.fiw.synapse.neoforge.gametest;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

import com.fiw.synapse.AppliedSynapse;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.ShapedRecipe;

/** Puts the ingredients of every recipe of the mod in a crafting grid, as a player would. */
final class RecipeCraftTests {
	private RecipeCraftTests() {
	}

	/** Each recipe makes its own item with every accepted ingredient, and no other loaded recipe wants the same grid. */
	static void everyRecipeCraftsItsItem(GameTestHelper helper) {
		List<String> problems = new ArrayList<>();
		var level = helper.getLevel();
		var manager = level.getServer().getRecipeManager();
		int crafted = 0;
		for (RecipeHolder<?> holder : manager.getRecipes()) {
			var id = holder.id();
			if (!id.getNamespace().equals(AppliedSynapse.MOD_ID) || holder.value().isSpecial()
					|| !(holder.value() instanceof CraftingRecipe recipe)) {
				continue;
			}
			crafted++;
			for (CraftingInput grid : grids(recipe)) {
				List<String> matching = manager.getRecipes().stream()
						.filter(other -> other.value() instanceof CraftingRecipe crafting && crafting.matches(grid, level))
						.map(other -> other.id().toString()).toList();
				if (!matching.equals(List.of(id.toString()))) {
					problems.add(id.getPath() + " with " + grid.items() + " matches " + matching);
				}
				ItemStack made = manager.getRecipeFor(RecipeType.CRAFTING, grid, level)
						.map(found -> found.value().assemble(grid, helper.getLevel().registryAccess())).orElse(ItemStack.EMPTY);
				if (!BuiltInRegistries.ITEM.getKey(made.getItem()).equals(id)) {
					problems.add(id.getPath() + " with " + grid.items() + " makes " + made);
				}
			}
		}
		helper.assertTrue(crafted > 30, "only " + crafted + " recipes tried");
		helper.assertTrue(problems.isEmpty(), String.join("; ", problems));
		helper.succeed();
	}

	/** The grid with the first choice everywhere, then one more grid for each other accepted item. */
	static List<CraftingInput> grids(CraftingRecipe recipe) {
		int width = 3;
		List<Optional<Ingredient>> slots;
		if (recipe instanceof ShapedRecipe shaped) {
			width = shaped.getWidth();
			slots = shaped.getIngredients().stream().map(i -> i.isEmpty() ? Optional.<Ingredient>empty() : Optional.of(i)).toList();
		} else {
			slots = new ArrayList<>(recipe.getIngredients().stream().map(Optional::of).toList());
			slots.addAll(Collections.nCopies(9 - slots.size(), Optional.empty()));
		}
		List<List<ItemStack>> choices = slots.stream()
				.map(slot -> slot.map(ingredient -> List.of(ingredient.getItems()))
						.orElse(List.of(ItemStack.EMPTY)))
				.toList();
		List<CraftingInput> grids = new ArrayList<>();
		List<ItemStack> first = choices.stream().map(List::getFirst).toList();
		grids.add(CraftingInput.of(width, first.size() / width, first));
		for (int slot = 0; slot < choices.size(); slot++) {
			for (ItemStack other : choices.get(slot).subList(1, choices.get(slot).size())) {
				List<ItemStack> grid = new ArrayList<>(first);
				grid.set(slot, other);
				grids.add(CraftingInput.of(width, first.size() / width, grid));
			}
		}
		return grids;
	}
}
