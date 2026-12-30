package com.fiw.synapse.encrypted;

import net.minecraft.core.RegistryAccess;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.CustomRecipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.SimpleCraftingRecipeSerializer;
import net.minecraft.world.level.Level;

import appeng.core.definitions.AEItems;

/**
 * Any storage cell AE2 can open plus an Engineering Processor, shapeless, makes an
 * Encrypted Storage Cell holding that cell with everything in it.
 */
public final class EncryptCellRecipe extends CustomRecipe {
	public static final RecipeSerializer<EncryptCellRecipe> SERIALIZER =
			new SimpleCraftingRecipeSerializer<>(EncryptCellRecipe::new);

	public EncryptCellRecipe(ResourceLocation id, CraftingBookCategory category) {
		super(id, category);
	}

	@Override
	public boolean canCraftInDimensions(int width, int height) {
		return width * height >= 2;
	}

	private static ItemStack result(CraftingContainer input) {
		ItemStack cell = ItemStack.EMPTY;
		boolean processor = false;
		int count = 0;
		for (int i = 0; i < input.getContainerSize(); i++) {
			ItemStack stack = input.getItem(i);
			if (stack.isEmpty()) {
				continue;
			}
			count++;
			if (cell.isEmpty() && EncryptedCellItem.maySeal(stack)) {
				cell = stack;
			} else if (stack.is(AEItems.ENGINEERING_PROCESSOR.asItem()) && !processor) {
				processor = true;
			} else {
				return ItemStack.EMPTY;
			}
		}
		return count == 2 && processor && !cell.isEmpty() ? EncryptedCellItem.seal(cell) : ItemStack.EMPTY;
	}

	@Override
	public boolean matches(CraftingContainer input, Level level) {
		return !result(input).isEmpty();
	}

	@Override
	public ItemStack assemble(CraftingContainer input, RegistryAccess registries) {
		return result(input);
	}

	@Override
	public RecipeSerializer<EncryptCellRecipe> getSerializer() {
		return SERIALIZER;
	}
}
