package com.fiw.synapse.neoforge.clienttest;

import java.util.List;

import org.jetbrains.annotations.Nullable;

import com.fiw.synapse.AppliedSynapse;

import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.constants.RecipeTypes;
import mezz.jei.api.constants.VanillaTypes;
import mezz.jei.api.recipe.IFocus;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.runtime.IJeiRuntime;

import net.minecraft.client.gui.screens.Screen;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/** What JEI says, for {@link JeiScenario}. JEI finds and makes it by its annotation. */
@JeiPlugin
public final class JeiView implements IModPlugin {
	@Nullable
	private static IJeiRuntime runtime;

	@Override
	public ResourceLocation getPluginUid() {
		return AppliedSynapse.id("clienttest");
	}

	@Override
	public void onRuntimeAvailable(IJeiRuntime available) {
		runtime = available;
	}

	static boolean ready() {
		return runtime != null;
	}

	/** How many crafting recipes JEI lists that make this item. */
	static long making(ItemStack stack) {
		return recipes(focus(RecipeIngredientRole.OUTPUT, stack));
	}

	/** How many crafting recipes JEI lists that use this item. */
	static long using(ItemStack stack) {
		return recipes(focus(RecipeIngredientRole.INPUT, stack));
	}

	private static long recipes(IFocus<ItemStack> focus) {
		return runtime.getRecipeManager().createRecipeLookup(RecipeTypes.CRAFTING).limitFocus(List.of(focus)).get()
				.count();
	}

	/** How many entries of this item JEI's list has. */
	static long listed(Item item) {
		return runtime.getIngredientManager().getAllItemStacks().stream().filter(stack -> stack.is(item)).count();
	}

	static void showMaking(ItemStack stack) {
		runtime.getRecipesGui().show(focus(RecipeIngredientRole.OUTPUT, stack));
	}

	/** Drops the item on the first slot of the open screen that takes it, and says how many slots would. */
	static int drop(Screen screen, ItemStack stack) {
		var typed = runtime.getIngredientManager().createTypedIngredient(VanillaTypes.ITEM_STACK, stack).orElseThrow();
		int slots = 0;
		for (var handler : runtime.getScreenHelper().getGhostIngredientHandlers(screen)) {
			var targets = handler.getTargetsTyped(screen, typed, true);
			if (slots == 0 && !targets.isEmpty()) {
				targets.getFirst().accept(stack);
			}
			slots += targets.size();
		}
		return slots;
	}

	private static IFocus<ItemStack> focus(RecipeIngredientRole role, ItemStack stack) {
		return runtime.getJeiHelpers().getFocusFactory().createFocus(role, VanillaTypes.ITEM_STACK, stack);
	}
}
