package com.fiw.synapse.fabric.mixin.client;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

import com.fiw.synapse.fabric.client.model.LayeredModel;
import com.mojang.blaze3d.vertex.PoseStack;

import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.block.model.ItemTransforms;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.world.item.ItemStack;

/** An item with a model of its own for slots. A model is not told where it is drawn. Before Fabric's own renderer. */
@Mixin(value = ItemRenderer.class, priority = 900)
abstract class SlotModelMixin {
	@ModifyVariable(method = "render", at = @At("HEAD"), argsOnly = true)
	private BakedModel synapse$inSlot(BakedModel model, ItemStack stack, ItemTransforms.TransformType where, boolean left,
			PoseStack pose, MultiBufferSource buffers, int light, int overlay, BakedModel same) {
		return where == ItemTransforms.TransformType.GUI && model instanceof LayeredModel.InGui item ? item.gui() : model;
	}
}
