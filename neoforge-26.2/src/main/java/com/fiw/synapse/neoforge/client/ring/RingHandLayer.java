package com.fiw.synapse.neoforge.client.ring;

import com.fiw.synapse.AppliedSynapse;
import com.fiw.synapse.neoforge.ring.RingAttachments;
import com.fiw.synapse.ring.RingContent;
import com.fiw.synapse.ring.RingLookData;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;

import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.ClientAvatarEntity;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.component.DataComponents;
import net.minecraft.util.context.ContextKey;
import net.minecraft.world.entity.Avatar;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.PlayerModelType;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

import net.neoforged.neoforge.client.renderstate.AvatarRenderStateModifier;

/**
 * Draws the worn ring as a small band on the hand that holds no main item. Its fluix line and
 * crystal glow for half a second after a card fired.
 */
final class RingHandLayer extends RenderLayer<AvatarRenderState, PlayerModel> {
	static final ContextKey<ItemStackRenderState> RING = new ContextKey<>(AppliedSynapse.id("worn_ring"));
	/** Ticks the lines stay lit after a card fired. */
	private static final long PULSE_TICKS = 10;
	/** Middle of the band along the arm, in the worn model's pixels. */
	private static final float BAND_Z = 8.3F;

	RingHandLayer(RenderLayerParent<AvatarRenderState, PlayerModel> parent) {
		super(parent);
	}

	/** Fills the render state with the ring model, for players who wear one. */
	static final class Modifier extends AvatarRenderStateModifier {
		// The same two stacks for every wearer and frame. They are only read, to pick the model.
		private ItemStack plain;
		private ItemStack glowing;

		@Override
		public <T extends Avatar & ClientAvatarEntity> void accept(T avatar, AvatarRenderState state) {
			if (!(avatar instanceof AbstractClientPlayer player)) {
				return;
			}
			RingLookData look = player.getData(RingAttachments.LOOK);
			if (!look.worn()) {
				return;
			}
			boolean lit = look.isLit(player.level().getGameTime(), PULSE_TICKS);
			if (plain == null) {
				plain = stack("me_ring_worn");
				glowing = stack("me_ring_worn_lit");
			}
			ItemStackRenderState model = new ItemStackRenderState();
			Minecraft.getInstance().getItemModelResolver().updateForTopItem(model, lit ? glowing : plain,
					ItemDisplayContext.NONE, player.level(), player, player.getId());
			state.setRenderData(RING, model);
		}

		private static ItemStack stack(String model) {
			ItemStack stack = new ItemStack(RingContent.ring.get());
			stack.set(DataComponents.ITEM_MODEL, AppliedSynapse.id(model));
			return stack;
		}
	}

	@Override
	public void submit(PoseStack pose, SubmitNodeCollector collector, int light, AvatarRenderState state, float yRot,
			float xRot) {
		ItemStackRenderState model = state.getRenderData(RING);
		if (model == null || model.isEmpty()) {
			return;
		}
		HumanoidArm arm = state.mainArm.getOpposite();
		pose.pushPose();
		getParentModel().translateToHand(state, arm, pose);
		// The same turn ItemInHandLayer gives a held item: the arm then runs along z.
		pose.mulPose(Axis.XP.rotationDegrees(-90.0F));
		pose.mulPose(Axis.YP.rotationDegrees(180.0F));
		// The model is drawn for an outer edge at x 4 of a left hand. In this space the skin's
		// edge is at 6, or 6.5 on slim arms, whose hand is moved half a pixel.
		float edge = state.skin.model() == PlayerModelType.SLIM ? 2.5F : 2.0F;
		if (arm == HumanoidArm.LEFT) {
			pose.translate((edge - 1.0F) / 16.0F, 0.0F, -0.5F);
		} else {
			// Turned, not mirrored, so the stone stays on the back of the hand and no face flips.
			pose.translate((1.0F - edge) / 16.0F, 0.0F, (2 * BAND_Z - 24.0F) / 16.0F);
			pose.mulPose(Axis.YP.rotationDegrees(180.0F));
		}
		model.submit(pose, collector, light, OverlayTexture.NO_OVERLAY, state.outlineColor);
		pose.popPose();
	}
}
