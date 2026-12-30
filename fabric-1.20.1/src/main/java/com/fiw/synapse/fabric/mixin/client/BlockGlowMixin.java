package com.fiw.synapse.fabric.mixin.client;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import com.fiw.synapse.fabric.client.model.GlowingQuad;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;

import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.block.ModelBlockRenderer;

/** Our glowing faces stay bright on moving machine parts. */
@Mixin(ModelBlockRenderer.class)
abstract class BlockGlowMixin {
	@WrapOperation(method = "renderQuadList", at = @At(value = "INVOKE",
			target = "Lcom/mojang/blaze3d/vertex/VertexConsumer;putBulkData(Lcom/mojang/blaze3d/vertex/PoseStack$Pose;Lnet/minecraft/client/renderer/block/model/BakedQuad;FFFII)V"))
	private static void synapse$glow(VertexConsumer to, PoseStack.Pose pose, BakedQuad quad, float red, float green, float blue,
			int light, int overlay, Operation<Void> put) {
		put.call(to, pose, quad, red, green, blue, GlowingQuad.brightest(quad, light), overlay);
	}
}
