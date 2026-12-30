package com.fiw.synapse.client.hud;

import com.fiw.synapse.client.hud.draw.HudCanvas;
import com.fiw.synapse.client.hud.draw.HudMesh;
import com.fiw.synapse.client.hud.draw.HudPath;

import net.minecraft.client.AttackIndicatorStatus;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemStack;

/**
 * The hotbar. At rest it is the item in hand over nine small marks; a change of slot, a new
 * item, experience or a low food bar opens it into all nine slots with the experience over
 * them. Items draw through vanilla's own calls, so counts, durability, cooldowns and other
 * mods' marks all show.
 */
final class HoloHotbar {
	private static final float SPACING = 21;
	private static final float HALF = 4 * SPACING;
	/** Middle of the middle slot above the lower edge of the screen. */
	private static final int BASE = 14;
	/** How much higher the outer slots sit than the middle one. */
	private static final float RISE = 5;
	private static final float OFFHAND = 109;
	/** From the middle of the screen to the outside of the offhand item. */
	static final int REACH = 118;

	private HoloHotbar() {
	}

	private static float y(int height, float dx) {
		float t = dx / HALF;
		return height - BASE - RISE * t * t;
	}

	/** Height of the experience line, where vanilla's locator dots go. */
	static float edgeY(int height, float dx) {
		return y(height, dx) - 13;
	}

	private static HudPath edge(HudCanvas canvas, float share) {
		return HudPath.curve(32, t -> canvas.width / 2F - 90 + 180 * share * t,
				t -> edgeY(canvas.height, -90 + 180 * share * t));
	}

	/** The off hand is opposite the main arm: -1 is left. */
	private static int side(HumanoidArm mainArm) {
		return mainArm == HumanoidArm.RIGHT ? -1 : 1;
	}

	static void draw(HudCanvas canvas, Minecraft minecraft, DeltaTracker delta) {
		var player = minecraft.player;
		boolean hungry = minecraft.gameMode.canHurtPlayer() && player.getFoodData().getFoodLevel() <= 6;
		float open = HudMotion.ease("bar", HudMotion.barRecent() || hungry || HudSettings.showAll.getAsBoolean());
		float cx = canvas.width / 2F;
		int height = canvas.height;
		int selected = player.getInventory().getSelectedSlot();

		canvas.fade(1 - open, () -> canvas.mesh().disc(cx, height - 18, 11, HudMesh.fade(HudPalette.GLASS, 0.4F)));
		canvas.fade(open, () -> {
			HudPath band = HudPath.curve(30, t -> cx - 104 + 208 * t, t -> y(height, -104 + 208 * t));
			canvas.mesh().shade(band, t -> 21, t -> HudMesh.fade(HudPalette.GLASS, 0.5F * ends(t)));
		});
		for (int slot = 0; slot < 9; slot++) {
			float dx = (slot - 4) * (5 + 16 * open);
			float t = dx / HALF;
			float y = height - 4 - 5 * open * t * t;
			boolean chosen = slot == selected;
			float half = chosen ? 2.4F + 5 * open : 1.4F + 4 * open;
			canvas.mesh().line(cx + dx - half, y, cx + dx + half, y, 2.4F,
					HudMesh.fade(HudPalette.BACK, 0.45F));
			canvas.mesh().line(cx + dx - half, y, cx + dx + half, y, 1.1F,
					chosen ? HudPalette.CYAN : HudMesh.fade(HudPalette.STEEL, 0.6F));
		}
		canvas.fade(open, () -> experience(canvas, minecraft));
		charge(canvas, minecraft, cx, open);
		canvas.flush();
		items(canvas.graphics, minecraft, delta, height, open);
	}

	private static float ends(float t) {
		return Math.clamp((1 - Math.abs(2 * t - 1)) / 0.18F, 0, 1);
	}

	/** Over the slots: experience, or a mount's jump while there is one to charge. */
	private static void experience(HudCanvas canvas, Minecraft minecraft) {
		var player = minecraft.player;
		boolean counts = minecraft.gameMode.hasExperience();
		var ride = player.jumpableVehicle();
		if (ride != null) {
			boolean cooling = ride.getJumpCooldown() > 0;
			line(canvas, cooling ? 1 : player.getJumpRidingScale(), cooling ? HudPalette.WITHER : HudPalette.AMBER);
		} else if (counts && player.getXpNeededForNextLevel() > 0) {
			line(canvas, player.experienceProgress, HudPalette.LIME);
		}
		if (counts && player.experienceLevel > 0) {
			canvas.center(Integer.toString(player.experienceLevel), canvas.width / 2F, canvas.height - 37, 1,
					HudPalette.LIME);
		}
	}

	private static void line(HudCanvas canvas, float share, int color) {
		canvas.mesh().stroke(edge(canvas, 1), 1.2F, HudMesh.fade(color, 0.22F));
		if (share > 0.005F) {
			canvas.mesh().stroke(edge(canvas, share), 1.2F, color);
		}
	}

	/** The attack charge beside the slots, for players who chose that in the video settings. */
	private static void charge(HudCanvas canvas, Minecraft minecraft, float cx, float open) {
		float charge = minecraft.player.getAttackStrengthScale(0);
		if (minecraft.options.attackIndicator().get() != AttackIndicatorStatus.HOTBAR || charge >= 1) {
			return;
		}
		float x = cx - side(minecraft.player.getMainArm()) * (22 + 92 * open);
		float y = canvas.height - 18;
		canvas.mesh().stroke(HudPath.arc(x, y, 5, 0, 360), 2.4F, HudMesh.fade(HudPalette.BACK, 0.5F));
		canvas.mesh().stroke(HudPath.arc(x, y, 5, 0, 360), 1, HudMesh.fade(HudPalette.PINK, 0.25F));
		canvas.mesh().stroke(HudPath.arc(x, y, 5, -90, -90 + 360 * charge), 1, HudPalette.PINK);
	}

	/** Items cannot fade, so halfway open the one in hand gives way to a row that spreads out. */
	private static void items(GuiGraphicsExtractor graphics, Minecraft minecraft, DeltaTracker delta, int height,
			float open) {
		var player = minecraft.player;
		int cx = graphics.guiWidth() / 2;
		int selected = player.getInventory().getSelectedSlot();
		if (open < 0.5F) {
			item(graphics, minecraft, delta, player.getInventory().getItem(selected), cx - 8, height - 26, selected + 1);
			return;
		}
		for (int slot = 0; slot < 9; slot++) {
			float dx = (slot - 4) * SPACING * open;
			item(graphics, minecraft, delta, player.getInventory().getItem(slot), cx + Math.round(dx) - 8,
					Math.round(y(height, dx)) - 8 - (slot == selected ? 2 : 0), slot + 1);
		}
		int side = side(player.getMainArm());
		item(graphics, minecraft, delta, player.getOffhandItem(), Math.round(cx + side * OFFHAND * open) - 8,
				Math.round(y(height, OFFHAND)) - 8, 10);
	}

	private static void item(GuiGraphicsExtractor graphics, Minecraft minecraft, DeltaTracker delta, ItemStack stack,
			int x, int y, int seed) {
		if (stack.isEmpty()) {
			return;
		}
		// A stack that was just picked up pops, as in vanilla.
		float pop = stack.getPopTime() - delta.getGameTimeDeltaPartialTick(false);
		if (pop > 0) {
			float squeeze = 1 + pop / 5;
			graphics.pose().pushMatrix();
			graphics.pose().translate(x + 8, y + 12);
			graphics.pose().scale(1 / squeeze, (squeeze + 1) / 2);
			graphics.pose().translate(-(x + 8), -(y + 12));
		}
		graphics.item(minecraft.player, stack, x, y, seed);
		if (pop > 0) {
			graphics.pose().popMatrix();
		}
		graphics.itemDecorations(minecraft.font, stack, x, y);
	}
}
