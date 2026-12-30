package com.fiw.synapse.client.hud.draw;

import java.util.Locale;

import org.joml.Vector3f;

import com.fiw.synapse.AppliedSynapse;
import com.mojang.blaze3d.systems.RenderSystem;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;

/** The visor's pixel icons: eleven pixels wide with a dark edge around them. */
public enum HudIcon {
	RING(10),
	CELL(10),
	CPU(11),
	FOOD(10),
	FOOD_HUNGER(10),
	ARROW(11),
	ROCKET(11),
	HEART(10),
	HEART_POISON(10),
	HEART_WITHER(10),
	HEART_FROZEN(10),
	MOUNT(11),
	ARMOR(10),
	AIR(10),
	DONE(8),
	INTRUDER(10),
	LOW(7),
	PROBLEM(11),
	LOCK(11),
	LINK(11),
	WAYPOINT(11),
	MARK(11);

	private static final int WIDTH = 11;
	private final int height;
	private final ResourceLocation sprite = AppliedSynapse.id("textures/gui/sprites/hud/" + name().toLowerCase(Locale.ROOT) + ".png");

	HudIcon(int height) {
		this.height = height;
	}

	/**
	 * Around this point of the current pose. The icon itself is never leaned or shrunk, and
	 * starts on a whole screen pixel, so every one of its pixels stays the same size.
	 */
	void draw(GuiGraphics graphics, float x, float y, float alpha) {
		var pose = graphics.pose();
		Vector3f at = pose.last().pose().transformPosition(x, y, 0, new Vector3f());
		float scale = (float) Minecraft.getInstance().getWindow().getGuiScale();
		pose.pushPose();
		pose.setIdentity();
		pose.translate(Math.round((at.x - WIDTH / 2F) * scale) / scale - 1,
				Math.round((at.y - height / 2F) * scale) / scale - 1, at.z);
		RenderSystem.enableBlend();
		RenderSystem.defaultBlendFunc();
		graphics.setColor(1, 1, 1, alpha);
		graphics.blit(sprite, 0, 0, 0, 0, WIDTH + 2, height + 2, WIDTH + 2, height + 2);
		graphics.setColor(1, 1, 1, 1);
		pose.popPose();
	}
}
