package com.fiw.synapse.mixin;

import java.util.Optional;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.fiw.synapse.admin.FeatureToggleManager;

import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeInput;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;

/**
 * Prevents crafting any Applied Synapse item disabled by an admin feature toggle, live without
 * reloading datapacks. The recipes stay registered so worlds and recipe viewers do not break.
 */
@Mixin(RecipeManager.class)
public abstract class RecipeManagerMixin {
	@Inject(method = "getRecipeFor(Lnet/minecraft/world/item/crafting/RecipeType;Lnet/minecraft/world/item/crafting/RecipeInput;Lnet/minecraft/world/level/Level;)Ljava/util/Optional;",
			at = @At("RETURN"), cancellable = true)
	private <I extends RecipeInput, T extends Recipe<I>> void synapse$blockDisabled(
			RecipeType<T> type, I input, Level level, CallbackInfoReturnable<Optional<RecipeHolder<T>>> cir) {
		synapse$filter(input, level, cir);
	}

	@Inject(method = "getRecipeFor(Lnet/minecraft/world/item/crafting/RecipeType;Lnet/minecraft/world/item/crafting/RecipeInput;Lnet/minecraft/world/level/Level;Lnet/minecraft/world/item/crafting/RecipeHolder;)Ljava/util/Optional;",
			at = @At("RETURN"), cancellable = true)
	private <I extends RecipeInput, T extends Recipe<I>> void synapse$blockDisabledCached(
			RecipeType<T> type, I input, Level level, RecipeHolder<T> lastRecipe,
			CallbackInfoReturnable<Optional<RecipeHolder<T>>> cir) {
		synapse$filter(input, level, cir);
	}

	private static <I extends RecipeInput, T extends Recipe<I>> void synapse$filter(
			I input, Level level, CallbackInfoReturnable<Optional<RecipeHolder<T>>> cir) {
		if (!FeatureToggleManager.hasAnyDisabled()) {
			return;
		}
		Optional<RecipeHolder<T>> found = cir.getReturnValue();
		if (found.isPresent()) {
			ItemStack result = found.get().value().assemble(input, level.registryAccess());
			if (!FeatureToggleManager.isStackEnabled(result)) {
				cir.setReturnValue(Optional.empty());
			}
		}
	}
}
