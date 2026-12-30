package com.fiw.synapse.fabric.mixin.client;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import com.fiw.synapse.fabric.client.model.SpecialModels;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;

import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.ModelBakery;
import net.minecraft.client.resources.model.ModelState;
import net.minecraft.resources.ResourceLocation;

/** Hands our own models over once they are baked. Fabric has no event for it on this version. */
@Mixin(ModelBakery.class)
abstract class BakedModelMixin {
	@ModifyReturnValue(method = "bake(Lnet/minecraft/resources/ResourceLocation;Lnet/minecraft/client/resources/model/ModelState;)Lnet/minecraft/client/resources/model/BakedModel;",
			at = @At("RETURN"))
	private BakedModel synapse$own(BakedModel model, ResourceLocation id, ModelState state) {
		return SpecialModels.baked((ModelBakery) (Object) this, id, state, model);
	}
}
