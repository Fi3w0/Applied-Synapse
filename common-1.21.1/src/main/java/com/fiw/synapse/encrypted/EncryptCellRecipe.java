package com.fiw.synapse.encrypted;

import net.minecraft.world.item.crafting.SimpleCraftingRecipeSerializer;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.core.HolderLookup;
import com.mojang.serialization.MapCodec;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CustomRecipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.level.Level;

import appeng.core.definitions.AEItems;

/**
 * Any storage cell AE2 can open plus an Engineering Processor, shapeless, makes an
 * Encrypted Storage Cell holding that cell with everything in it.
 */
public final class EncryptCellRecipe extends CustomRecipe {
	public static final EncryptCellRecipe INSTANCE = new EncryptCellRecipe();
	public static final RecipeSerializer<EncryptCellRecipe> SERIALIZER =
			new SimpleCraftingRecipeSerializer<>(category -> INSTANCE);

	private EncryptCellRecipe() {
		super(CraftingBookCategory.MISC);
	}

	@Override
	public boolean canCraftInDimensions(int width, int height) {
		return width * height >= 2;
	}

	private static ItemStack result(CraftingInput input) {
		if (input.ingredientCount() != 2) {
			return ItemStack.EMPTY;
		}
		ItemStack cell = ItemStack.EMPTY;
		boolean processor = false;
		for (int i = 0; i < input.size(); i++) {
			ItemStack stack = input.getItem(i);
			if (stack.isEmpty()) {
				continue;
			}
			if (cell.isEmpty() && EncryptedCellItem.maySeal(stack)) {
				cell = stack;
			} else if (stack.is(AEItems.ENGINEERING_PROCESSOR.asItem()) && !processor) {
				processor = true;
			} else {
				return ItemStack.EMPTY;
			}
		}
		return processor && !cell.isEmpty() ? EncryptedCellItem.seal(cell) : ItemStack.EMPTY;
	}

	@Override
	public boolean matches(CraftingInput input, Level level) {
		return !result(input).isEmpty();
	}

	@Override
	public ItemStack assemble(CraftingInput input, HolderLookup.Provider registries) {
		return result(input);
	}

	@Override
	public RecipeSerializer<EncryptCellRecipe> getSerializer() {
		return SERIALIZER;
	}
}
