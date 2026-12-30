package com.fiw.synapse.client.ring;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.PlayerModelPart;

/**
 * The player's own arm under a ring held in first person. Vanilla draws no arm with an item, which leaves
 * the ring floating. The arm goes through the same moves as the item, so both swing as one.
 */
public final class HeldRingArm {
	/** The middle of the hand's end in the arm's own model: the shoulder's place, then the arm at its small tilt. */
	private static final float TILT = 0.1F;
	private static final float HAND_X = (5 + Mth.cos(TILT) + 10 * Mth.sin(TILT)) / 16;
	private static final float HAND_Y = (2 - Mth.sin(TILT) + 10 * Mth.cos(TILT)) / 16;

	private HeldRingArm() {
	}

	/** Called right before the game draws the held ring; leaves {@code pose} as it was. */
	public static void submit(PoseStack pose, SubmitNodeCollector collector, int light, HumanoidArm arm, float swing,
			float lowered) {
		Minecraft minecraft = Minecraft.getInstance();
		LocalPlayer player = minecraft.player;
		if (player == null || player.isInvisible() || player.isScoping()) {
			return;
		}
		boolean right = arm == HumanoidArm.RIGHT;
		int side = right ? 1 : -1;
		pose.pushPose();
		followItem(pose, side, swing, lowered);
		// The hand end goes under the band, the arm down and to the side.
		pose.translate(0, 0.33F, -0.06F);
		pose.rotate(Axis.ZP.rotationDegrees(side * 20));
		pose.rotate(Axis.XP.rotationDegrees(-35));
		pose.rotate(Axis.YP.rotationDegrees(side * 90));
		pose.translate(side * HAND_X, -HAND_Y, 0);
		if (minecraft.getEntityRenderDispatcher().getPlayerRenderers().get(player.getSkin().model())
				instanceof AvatarRenderer<?> renderer) {
			var skin = player.getSkin().body().texturePath();
			if (right) {
				renderer.renderRightHand(pose, collector, light, skin,
						player.isModelPartShown(PlayerModelPart.RIGHT_SLEEVE));
			} else {
				renderer.renderLeftHand(pose, collector, light, skin,
						player.isModelPartShown(PlayerModelPart.LEFT_SLEEVE));
			}
		}
		pose.popPose();
	}

	/** What ItemInHandRenderer does to an item that is swung, not eaten or drawn. */
	private static void followItem(PoseStack pose, int side, float swing, float lowered) {
		float root = Mth.sqrt(swing);
		float strike = Mth.sin(root * Mth.PI);
		pose.translate(side * 0.56F, -0.52F - lowered * 0.6F, -0.72F);
		pose.translate(side * -0.4F * strike, 0.2F * Mth.sin(root * Mth.TWO_PI), -0.2F * Mth.sin(swing * Mth.PI));
		pose.rotate(Axis.YP.rotationDegrees(side * (45 - 20 * Mth.sin(swing * swing * Mth.PI))));
		pose.rotate(Axis.ZP.rotationDegrees(side * strike * -20));
		pose.rotate(Axis.XP.rotationDegrees(strike * -80));
		pose.rotate(Axis.YP.rotationDegrees(side * -45));
	}
}
