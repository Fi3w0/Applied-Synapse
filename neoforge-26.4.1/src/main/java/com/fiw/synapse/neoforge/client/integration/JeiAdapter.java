package com.fiw.synapse.neoforge.client.integration;

import java.util.List;

import com.fiw.synapse.AppliedSynapse;
import com.fiw.synapse.encrypted.EncryptedCellItem;
import com.fiw.synapse.encrypted.EncryptedContent;
import com.fiw.synapse.ring.RingContent;

import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.constants.RecipeTypes;
import mezz.jei.api.ingredients.subtypes.UidContext;
import mezz.jei.api.registration.IRecipeRegistration;
import mezz.jei.api.registration.ISubtypeRegistration;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.ShapelessRecipe;

import appeng.api.implementations.items.IAEItemPowerStorage;
import appeng.api.ids.AEComponents;
import appeng.core.definitions.AEItems;

/**
 * Tells JEI how an Encrypted Storage Cell is made and which of our items come in kinds. The only
 * class that touches JEI, which finds it by its annotation. The real recipe takes any cell and
 * keeps what is in it, so JEI cannot read it: here every storage cell, those of other mods too,
 * gets an example of its own.
 */
@JeiPlugin
public final class JeiAdapter implements IModPlugin {
	@Override
	public Identifier getPluginUid() {
		return AppliedSynapse.id("jei");
	}

	@Override
	public void registerItemSubtypes(ISubtypeRegistration registration) {
		// Only the kind of cell inside counts, not its contents: any filled cell still finds its recipe.
		registration.registerSubtypeInterpreter(EncryptedContent.item.get(), (stack, context) -> {
			ItemStackTemplate inner = stack.get(EncryptedContent.sealedCell.get());
			return inner == null ? null : inner.item();
		});
		// The creative tab has an empty and a charged ring, like AE2's own tools. A recipe takes either.
		registration.registerSubtypeInterpreter(RingContent.ring.get(), (stack, context) ->
				context == UidContext.Recipe ? null : stack.get(AEComponents.STORED_ENERGY));
	}

	@Override
	public void registerRecipes(IRecipeRegistration registration) {
		List<RecipeHolder<CraftingRecipe>> examples = BuiltInRegistries.ITEM.stream().filter(JeiAdapter::isCell)
				.map(JeiAdapter::example).toList();
		registration.addRecipes(RecipeTypes.CRAFTING, examples);
	}

	/** AE2's portable cells, staff and cannon hold items too, but nobody would seal those. */
	private static boolean isCell(Item item) {
		return !(item instanceof IAEItemPowerStorage) && EncryptedCellItem.maySeal(new ItemStack(item));
	}

	private static RecipeHolder<CraftingRecipe> example(Item cell) {
		Identifier id = BuiltInRegistries.ITEM.getKey(cell);
		return new RecipeHolder<>(
				ResourceKey.create(Registries.RECIPE,
						AppliedSynapse.id("jei/encrypt/" + id.getNamespace() + "/" + id.getPath())),
				new ShapelessRecipe(new Recipe.CommonInfo(false),
						new CraftingRecipe.CraftingBookInfo(CraftingBookCategory.MISC, ""),
						ItemStackTemplate.fromNonEmptyStack(EncryptedCellItem.seal(new ItemStack(cell))),
						List.of(Ingredient.of(cell), Ingredient.of(AEItems.ENGINEERING_PROCESSOR.asItem()))));
	}
}
