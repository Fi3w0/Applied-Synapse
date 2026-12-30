package com.fiw.synapse.client.hud;

import com.fiw.synapse.client.hud.draw.HudCanvas;
import com.fiw.synapse.client.hud.draw.HudMesh;
import com.fiw.synapse.client.ring.RingView;
import com.fiw.synapse.ring.RingStatusPayload;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.GameType;

/**
 * The visor a worn ring puts over the view, in place of the vanilla hearts, food, armour, air,
 * hotbar, experience and crosshair. {@link #replacesVanilla} tells the loader when to hide those.
 */
public final class CyberHud {
	private static final HudMesh MESH = new HudMesh();

	private CyberHud() {
	}

	/** True when the player sees their own non-spectator view. */
	public static boolean isPlayerView(Minecraft minecraft) {
		return minecraft.player != null && minecraft.gameMode != null
				// A spectator has vanilla's own menu, and may look through another player's eyes.
				&& minecraft.gameMode.getPlayerMode() != GameType.SPECTATOR
				&& minecraft.getCameraEntity() == minecraft.player;
	}

	/** Whether the visor stands in for the vanilla parts right now. */
	public static boolean replacesVanilla() {
		Minecraft minecraft = Minecraft.getInstance();
		return HudSettings.current.get().replaceVanilla() && RingView.status().worn() && isPlayerView(minecraft);
	}

	public static void render(GuiGraphicsExtractor graphics) {
		DeltaTracker delta = graphics.deltaTracker();
		Minecraft minecraft = Minecraft.getInstance();
		if (minecraft.gui.hud.isHidden() || !isPlayerView(minecraft)) {
			return;
		}
		RingStatusPayload status = RingView.status();
		if (!status.worn()) {
			HudMotion.close();
			return;
		}
		var player = minecraft.player;
		HudMotion.update(player);
		if (!replacesVanilla()) {
			return;
		}
		HudCanvas canvas = new HudCanvas(graphics, MESH);
		LivingEntity mount = player.getVehicle() instanceof LivingEntity living && living.showVehicleHealth() ? living
				: null;
		if (minecraft.gameMode.canHurtPlayer()) {
			VitalPanes.draw(canvas, player, mount);
		} else if (mount != null) {
			VitalPanes.mount(canvas, player, mount);
		}
		HoloHotbar.draw(canvas, minecraft, delta);
		LocatorDots.draw(graphics, minecraft, delta);
		Crosshair.draw(canvas, minecraft, delta.getGameTimeDeltaPartialTick(false));
		canvas.flush();
	}
}
