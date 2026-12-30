package com.fiw.synapse.mixin;

import java.util.Optional;

import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.fiw.synapse.admin.FeatureToggleManager;
import com.mojang.datafixers.util.Pair;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;

/**
 * Prevents crafting any Applied Synapse item disabled by an admin feature toggle, live without
 * reloading datapacks. The recipes stay registered so worlds and recipe viewers do not break.
 */
@Mixin(RecipeManager.class)
public abstract class RecipeManagerMixin {
	@Inject(method = "getRecipeFor(Lnet/minecraft/world/item/crafting/RecipeType;Lnet/minecraft/world/Container;Lnet/minecraft/world/level/Level;)Ljava/util/Optional;",
			at = @At("RETURN"), cancellable = true)
	private <C extends Container, T extends Recipe<C>> void synapse$blockDisabled(
			RecipeType<T> type, C input, Level level, CallbackInfoReturnable<Optional<T>> cir) {
		if (!FeatureToggleManager.hasAnyDisabled()) {
			return;
		}
		Optional<T> found = cir.getReturnValue();
		if (found.isPresent()) {
			ItemStack result = found.get().assemble(input, level.registryAccess());
			if (!FeatureToggleManager.isStackEnabled(result)) {
				cir.setReturnValue(Optional.empty());
			}
		}
	}

	@Inject(method = "getRecipeFor(Lnet/minecraft/world/item/crafting/RecipeType;Lnet/minecraft/world/Container;Lnet/minecraft/world/level/Level;Lnet/minecraft/resources/ResourceLocation;)Ljava/util/Optional;",
			at = @At("RETURN"), cancellable = true)
	private <C extends Container, T extends Recipe<C>> void synapse$blockDisabledCached(
			RecipeType<T> type, C input, Level level, @Nullable ResourceLocation lastRecipe,
			CallbackInfoReturnable<Optional<Pair<ResourceLocation, T>>> cir) {
		if (!FeatureToggleManager.hasAnyDisabled()) {
			return;
		}
		Optional<Pair<ResourceLocation, T>> found = cir.getReturnValue();
		if (found.isPresent()) {
			ItemStack result = found.get().getSecond().assemble(input, level.registryAccess());
			if (!FeatureToggleManager.isStackEnabled(result)) {
				cir.setReturnValue(Optional.empty());
			}
		}
	}
}
