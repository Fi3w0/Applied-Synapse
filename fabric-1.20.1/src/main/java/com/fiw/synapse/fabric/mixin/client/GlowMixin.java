package com.fiw.synapse.fabric.mixin.client;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import com.fiw.synapse.fabric.client.model.GlowingQuad;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;

import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.entity.ItemRenderer;

/** Our glowing faces stay bright on items. */
@Mixin(ItemRenderer.class)
abstract class GlowMixin {
	@WrapOperation(method = "renderQuadList", at = @At(value = "INVOKE",
			target = "Lcom/mojang/blaze3d/vertex/VertexConsumer;putBulkData(Lcom/mojang/blaze3d/vertex/PoseStack$Pose;Lnet/minecraft/client/renderer/block/model/BakedQuad;FFFII)V"))
	private void synapse$glow(VertexConsumer to, PoseStack.Pose pose, BakedQuad quad, float red, float green, float blue,
			int light, int overlay, Operation<Void> put) {
		put.call(to, pose, quad, red, green, blue, GlowingQuad.brightest(quad, light), overlay);
	}
}
