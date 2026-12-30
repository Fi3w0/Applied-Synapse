package com.fiw.synapse.client.ring;

import com.fiw.synapse.AppliedSynapse;
import com.fiw.synapse.client.compat.ExtraModels;
import com.fiw.synapse.ring.RingContent;
import com.fiw.synapse.ring.RingLookData;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Vector3f;
import net.minecraft.resources.ResourceLocation;

import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.block.model.ItemTransforms;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemStack;


/**
 * Draws the worn ring as a small band on the hand that holds no main item. Its fluix line and
 * crystal glow for half a second after a card fired.
 */
public final class RingHandLayer extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
	public static final ResourceLocation PLAIN = AppliedSynapse.id("item/me_ring_worn");
	public static final ResourceLocation LIT = AppliedSynapse.id("item/me_ring_worn_lit");

	/** Ticks the lines stay lit after a card fired. */
	private static final long PULSE_TICKS = 10;
	/** Middle of the band along the arm, in the worn model's pixels. */
	private static final float BAND_Z = 8.3F;

	public RingHandLayer(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> parent) {
		super(parent);
	}

	@Override
	public void render(PoseStack pose, MultiBufferSource buffers, int light, AbstractClientPlayer player,
			float walk, float speed, float partial, float age, float yaw, float pitch) {
		RingLookData look = RingContent.look.of(player);
		if (!look.worn()) {
			return;
		}
		boolean lit = look.isLit(player.level.getGameTime(), PULSE_TICKS);
		var client = Minecraft.getInstance();
		var model = ExtraModels.find.apply(lit ? LIT : PLAIN);
		HumanoidArm arm = player.getMainArm().getOpposite();
		pose.pushPose();
		getParentModel().translateToHand(arm, pose);
		// The same turn ItemInHandLayer gives a held item: the arm then runs along z.
		pose.mulPose(Vector3f.XP.rotationDegrees(-90.0F));
		pose.mulPose(Vector3f.YP.rotationDegrees(180.0F));
		// The model is drawn for an outer edge at x 4 of a left hand. In this space the skin's
		// edge is at 6, or 6.5 on slim arms, whose hand is moved half a pixel.
		float edge = player.getModelName().equals("slim") ? 2.5F : 2.0F;
		if (arm == HumanoidArm.LEFT) {
			pose.translate((edge - 1.0F) / 16.0F, 0.0F, -0.5F);
		} else {
			// Turned, not mirrored, so the stone stays on the back of the hand and no face flips.
			pose.translate((1.0F - edge) / 16.0F, 0.0F, (2 * BAND_Z - 24.0F) / 16.0F);
			pose.mulPose(Vector3f.YP.rotationDegrees(180.0F));
		}
		client.getItemRenderer().render(new ItemStack(RingContent.ring.get()), ItemTransforms.TransformType.NONE, false,
				pose, buffers, light, OverlayTexture.NO_OVERLAY, model);
		pose.popPose();
	}
}
