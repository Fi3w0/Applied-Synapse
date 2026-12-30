package com.fiw.synapse.fabric.mixin.client;

import java.util.List;

import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.fiw.synapse.fabric.client.model.GlowingQuad;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;

import net.minecraft.client.color.item.ItemColors;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.world.item.ItemStack;

/** Our glowing faces stay bright on items. After Sodium, which puts a method of its own in place of this one. */
@Mixin(value = ItemRenderer.class, priority = 1100)
abstract class GlowMixin {
	@Shadow
	@Final
	private ItemColors itemColors;

	/** A list with such a face is drawn here as the game would, only with the light of each face. */
	@Inject(method = "renderQuadList", at = @At("HEAD"), cancellable = true)
	private void synapse$glow(PoseStack pose, VertexConsumer to, List<BakedQuad> quads, ItemStack stack, int light,
			int overlay, CallbackInfo call) {
		if (!GlowingQuad.anyIn(quads)) {
			return;
		}
		for (BakedQuad quad : quads) {
			int tint = !stack.isEmpty() && quad.isTinted() ? itemColors.getColor(stack, quad.getTintIndex()) : -1;
			to.putBulkData(pose.last(), quad, (tint >> 16 & 0xFF) / 255F, (tint >> 8 & 0xFF) / 255F, (tint & 0xFF) / 255F,
					GlowingQuad.brightest(quad, light), overlay);
		}
		call.cancel();
	}
}
