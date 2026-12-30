package com.fiw.synapse.fabric.mixin.client;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import com.fiw.synapse.AppliedSynapse;
import com.fiw.synapse.fabric.client.model.GlowingFace;
import com.fiw.synapse.fabric.client.model.GlowingQuad;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;

import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.block.model.BlockElement;
import net.minecraft.client.renderer.block.model.BlockElementFace;
import net.minecraft.client.renderer.block.model.BlockModel;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.ModelState;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;

/** Gives the faces of our own models their light. */
@Mixin(BlockModel.class)
abstract class FaceBakeMixin {
	@ModifyReturnValue(method = "bakeFace", at = @At("RETURN"))
	private static BakedQuad synapse$light(BakedQuad quad, BlockElement element, BlockElementFace face,
			TextureAtlasSprite sprite, Direction side, ModelState state, ResourceLocation model) {
		int light = ((GlowingFace) face).synapse$light();
		return light != 0 && model.getNamespace().equals(AppliedSynapse.MOD_ID) ? GlowingQuad.of(quad, light) : quad;
	}
}
