package com.fiw.synapse.fabric.mixin.client;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.fiw.synapse.client.ring.HeldRingArm;
import com.fiw.synapse.ring.MeRingItem;
import com.mojang.blaze3d.vertex.PoseStack;

import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;

/** Draws the arm under a held ring. */
@Mixin(ItemInHandRenderer.class)
abstract class HeldRingMixin {
	@Inject(method = "renderArmWithItem", at = @At("HEAD"))
	private void synapse$arm(AbstractClientPlayer player, float partial, float pitch, InteractionHand hand, float swing,
			ItemStack stack, float lowered, PoseStack pose, MultiBufferSource buffers, int light, CallbackInfo call) {
		if (MeRingItem.isRing(stack)) {
			var main = player.getMainArm();
			HeldRingArm.submit(pose, buffers, light, hand == InteractionHand.MAIN_HAND ? main : main.getOpposite(), swing, lowered);
		}
	}
}
