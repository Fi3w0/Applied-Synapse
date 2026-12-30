package com.fiw.synapse.client.integration.adapter;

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
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import com.fiw.synapse.ItemStackTemplate;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.ShapelessRecipe;

import appeng.api.implementations.items.IAEItemPowerStorage;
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
	public ResourceLocation getPluginUid() {
		return AppliedSynapse.id("jei");
	}

	@Override
	public void registerItemSubtypes(ISubtypeRegistration registration) {
		// Only the kind of cell inside counts, not its contents: any filled cell still finds its recipe.
		registration.registerSubtypeInterpreter(EncryptedContent.item.get(), (stack, context) -> {
			ItemStackTemplate inner = EncryptedContent.sealedCell.get(stack);
			return inner == null ? "" : BuiltInRegistries.ITEM.getKey(inner.create().getItem()).toString();
		});
		// The creative tab has an empty and a charged ring, like AE2's own tools. A recipe takes either.
		registration.registerSubtypeInterpreter(RingContent.ring.get(), (stack, context) ->
				context == UidContext.Recipe ? "" : String.valueOf(((IAEItemPowerStorage) stack.getItem()).getAECurrentPower(stack)));
	}

	@Override
	public void registerRecipes(IRecipeRegistration registration) {
		List<CraftingRecipe> examples = BuiltInRegistries.ITEM.stream().filter(JeiAdapter::isCell)
				.map(JeiAdapter::example).toList();
		registration.addRecipes(RecipeTypes.CRAFTING, examples);
	}

	/** AE2's portable cells, staff and cannon hold items too, but nobody would seal those. */
	private static boolean isCell(Item item) {
		return !(item instanceof IAEItemPowerStorage) && EncryptedCellItem.maySeal(new ItemStack(item));
	}

	private static CraftingRecipe example(Item cell) {
		ResourceLocation id = BuiltInRegistries.ITEM.getKey(cell);
		return new ShapelessRecipe(AppliedSynapse.id("jei/encrypt/" + id.getNamespace() + "/" + id.getPath()), "", CraftingBookCategory.MISC, EncryptedCellItem.seal(new ItemStack(cell)),
						net.minecraft.core.NonNullList.of(Ingredient.EMPTY, Ingredient.of(cell),
								Ingredient.of(AEItems.ENGINEERING_PROCESSOR.asItem())));
	}
}
