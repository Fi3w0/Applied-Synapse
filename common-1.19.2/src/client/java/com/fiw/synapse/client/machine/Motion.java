package com.fiw.synapse.client.machine;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Vector3f;

import net.minecraft.util.Mth;

/** How a machine's moving part is placed at a moment: moves the pose and draws, once per copy. */
@FunctionalInterface
public interface Motion {
	/** @param time game time in ticks; a machine without power is drawn at time 0 with on false */
	void draw(float time, boolean on, PoseStack pose, Runnable part);

	float PIXEL = 1.0F / 16.0F;

	/**
	 * Eight cubes in two layers of four. The layers take turns to make a quarter turn, and the
	 * whole stack opens and closes a little. Without power it rests, closed and lowered.
	 */
	static void stock(float time, boolean on, PoseStack pose, Runnable part) {
		float open = on ? 1.95F + 0.2F * Mth.sin(time * Mth.TWO_PI / 80.0F) : 1.6F;
		float lift = on ? -0.2F + 0.3F * Mth.sin(time * Mth.TWO_PI / 160.0F) : -0.9F;
		for (int layer = 0; layer < 2; layer++) {
			float turn = quarterTurn(time - 40.0F * layer, 80.0F, 24.0F) * (layer == 0 ? 1 : -1);
			for (int corner = 0; corner < 4; corner++) {
				pose.pushPose();
				pose.translate(0.5F, 0.5F + (lift + (layer == 0 ? -open : open)) * PIXEL, 0.5F);
				pose.mulPose(Vector3f.YP.rotationDegrees(turn + 90.0F * corner));
				pose.translate(open * PIXEL - 0.5F, -0.5F, open * PIXEL - 0.5F);
				part.run();
				pose.popPose();
			}
		}
	}

	/** Four plates in a shaft, one job each. They wait, move up one place together, and the top one leaves. */
	static void jobs(float time, boolean on, PoseStack pose, Runnable part) {
		float step = on ? smooth(Mth.positiveModulo(time, 40.0F) / 14.0F) : 0.0F;
		for (int place = 0; place < 4; place++) {
			// Whole at the four places; grows out of the base and shrinks away at the top.
			float size = place == 0 && on ? step : place == 3 && on ? 1.0F - step : 1.0F;
			if (size < 0.02F) {
				continue;
			}
			pose.pushPose();
			pose.translate(0.5F, (4.5F + 2.8F * (place + step - (on ? 0.5F : 0.0F))) * PIXEL, 0.5F);
			pose.scale(size, 1.0F, size);
			pose.translate(-0.5F, 0.0F, -0.5F);
			part.run();
			pose.popPose();
		}
	}

	/** A card that turns and hovers over the scanner. Without power it stands still, lower. */
	static void card(float time, boolean on, PoseStack pose, Runnable part) {
		pose.pushPose();
		pose.translate(0.5F, (on ? 6.8F + 0.4F * Mth.sin(time * Mth.TWO_PI / 80.0F) : 5.2F) * PIXEL, 0.5F);
		pose.mulPose(Vector3f.YP.rotationDegrees(time * 2.25F));
		pose.translate(-0.5F, 0.0F, -0.5F);
		part.run();
		pose.popPose();
	}

	/** Two coils that run along the rod against each other. Without power they lie on the base. */
	static void coils(float time, boolean on, PoseStack pose, Runnable part) {
		float wave = Mth.sin(time * Mth.TWO_PI / 80.0F);
		for (int coil = 0; coil < 2; coil++) {
			float y = on ? (coil == 0 ? -2.0F + wave * 1.4F : 2.0F - wave * 1.4F) : -3.5F + 1.2F * coil;
			pose.pushPose();
			pose.translate(0.0F, y * PIXEL, 0.0F);
			part.run();
			pose.popPose();
		}
	}

	private static float smooth(float step) {
		return step >= 1.0F ? 1.0F : (float) Mth.smoothstep(step);
	}

	/** Degrees of a turn that takes a quarter every period, moving for the given ticks and then resting. */
	static float quarterTurn(float time, float period, float moving) {
		return 90.0F * smooth(Mth.positiveModulo(time, period) / moving);
	}
}
