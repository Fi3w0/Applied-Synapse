package com.fiw.synapse.neoforge.client.integration;

import java.util.List;

import com.fiw.synapse.AppliedSynapse;
import com.fiw.synapse.encrypted.EncryptedCellItem;
import com.fiw.synapse.encrypted.EncryptedContent;
import com.fiw.synapse.ring.RingContent;

import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.constants.RecipeTypes;
import mezz.jei.api.gui.handlers.IGhostIngredientHandler;
import mezz.jei.api.ingredients.ITypedIngredient;
import mezz.jei.api.ingredients.subtypes.UidContext;
import mezz.jei.api.registration.IGuiHandlerRegistration;
import mezz.jei.api.registration.IRecipeRegistration;
import mezz.jei.api.registration.ISubtypeRegistration;

import net.minecraft.client.renderer.Rect2i;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.fluids.FluidStack;
import com.fiw.synapse.ItemStackTemplate;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.ShapelessRecipe;

import appeng.api.implementations.items.IAEItemPowerStorage;
import appeng.api.ids.AEComponents;
import appeng.api.stacks.AEFluidKey;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.GenericStack;
import appeng.client.gui.AEBaseScreen;
import appeng.core.definitions.AEItems;
import appeng.integration.modules.itemlists.DropTargets;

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
			ItemStackTemplate inner = stack.get(EncryptedContent.sealedCell.get());
			return inner == null ? "" : BuiltInRegistries.ITEM.getKey(inner.create().getItem()).toString();
		});
		// The creative tab has an empty and a charged ring, like AE2's own tools. A recipe takes either.
		registration.registerSubtypeInterpreter(RingContent.ring.get(), (stack, context) ->
				context == UidContext.Recipe ? "" : String.valueOf(stack.getOrDefault(AEComponents.STORED_ENERGY, 0D)));
	}

	@Override
	public void registerRecipes(IRecipeRegistration registration) {
		List<RecipeHolder<CraftingRecipe>> examples = BuiltInRegistries.ITEM.stream().filter(JeiAdapter::isCell)
				.map(JeiAdapter::example).toList();
		registration.addRecipes(RecipeTypes.CRAFTING, examples);
	}

	@Override
	public void registerGuiHandlers(IGuiHandlerRegistration registration) {
		// AE2 19 ships no JEI plugin of its own, so wire its DropTargets for our screens.
		// Register on the AEBaseScreen base class rather than concrete subclasses because JEI 19's
		// ScreenHelper.getGhostIngredientHandlers adds exact matches and then adds isInstance matches again.
		@SuppressWarnings({ "rawtypes", "unchecked" })
		Class<AEBaseScreen<?>> base = (Class) AEBaseScreen.class;
		registration.addGhostIngredientHandler(base, new IGhostIngredientHandler<>() {
			@Override
			public <I> List<Target<I>> getTargetsTyped(AEBaseScreen<?> gui, ITypedIngredient<I> ingredient,
					boolean doStart) {
				if (!gui.getClass().getName().startsWith("com.fiw.synapse.")) {
					return List.of();
				}
				GenericStack stack = toGeneric(ingredient.getIngredient());
				if (stack == null) {
					return List.of();
				}
				return DropTargets.getTargets(gui).stream()
						.filter(target -> target.canDrop(stack))
						.<Target<I>>map(target -> new Target<>() {
							@Override
							public Rect2i getArea() {
								return target.area();
							}

							@Override
							public void accept(I value) {
								GenericStack dropped = toGeneric(value);
								if (dropped != null) {
									target.drop(dropped);
								}
							}
						}).toList();
			}

			@Override
			public void onComplete() {
			}
		});
	}

	private static GenericStack toGeneric(Object value) {
		if (value instanceof ItemStack item && !item.isEmpty()) {
			return GenericStack.fromItemStack(item);
		}
		if (value instanceof FluidStack fluid && !fluid.isEmpty()) {
			return new GenericStack(AEFluidKey.of(fluid.getFluid()), fluid.getAmount());
		}
		return null;
	}

	/** AE2's portable cells, staff and cannon hold items too, but nobody would seal those. */
	private static boolean isCell(Item item) {
		return !(item instanceof IAEItemPowerStorage) && EncryptedCellItem.maySeal(new ItemStack(item));
	}

	private static RecipeHolder<CraftingRecipe> example(Item cell) {
		ResourceLocation id = BuiltInRegistries.ITEM.getKey(cell);
		return new RecipeHolder<>(
				AppliedSynapse.id("jei/encrypt/" + id.getNamespace() + "/" + id.getPath()),
				new ShapelessRecipe("", CraftingBookCategory.MISC, EncryptedCellItem.seal(new ItemStack(cell)),
						net.minecraft.core.NonNullList.of(Ingredient.EMPTY, Ingredient.of(cell),
								Ingredient.of(AEItems.ENGINEERING_PROCESSOR.asItem()))));
	}
}
