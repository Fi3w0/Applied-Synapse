package com.fiw.synapse.client;

import java.util.List;
import java.util.function.Function;

import org.jetbrains.annotations.Nullable;

import com.fiw.synapse.grid.PartTarget;

import com.mojang.blaze3d.vertex.PoseStack;

import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;

/**
 * Shows a device picked in a list: closes the screen, says how far it is and outlines its block
 * for a while, through walls too.
 */
public final class DeviceMarker {
	private static final String KEY = "message.applied_synapse.device.";
	private static final int MARGIN = 4;
	private static final int TICKS = 15 * 20;
	/** The pale blue AE2 marks a selected row with. */
	private static final int COLOR = 0xDAFFFF;

	@Nullable
	private static GlobalPos marked;
	private static long until;

	/** The lines of a row's tooltip: the name, the place, the facts, another dimension, and that a right click shows it. */
	public static List<Component> tooltip(String name, PartTarget target, Component facts) {
		var level = Minecraft.getInstance().level;
		ResourceKey<Level> dimension = target.dimension();
		BlockPos pos = target.pos();
		Component place = Component.translatable(KEY + "place", pos.getX(), pos.getY(), pos.getZ(),
				Component.translatable("side.applied_synapse." + target.side().getName()));
		Component hint = Component.translatable(KEY + "hint").withStyle(ChatFormatting.GRAY);
		return level == null || dimension.equals(level.dimension()) ? List.of(Component.literal(name), place, facts, hint)
				: List.of(Component.literal(name), place, Component.literal(dimension.location().toString()), facts, hint);
	}

	public static void show(String name, GlobalPos device) {
		Minecraft minecraft = Minecraft.getInstance();
		if (minecraft.player == null || minecraft.level == null) {
			return;
		}
		if (minecraft.screen != null) {
			minecraft.screen.onClose();
		}
		BlockPos pos = device.pos();
		if (!device.dimension().equals(minecraft.level.dimension())) {
			var id = device.dimension().location();
			String dim = id.getNamespace().equals("minecraft") ? id.getPath() : id.toString();
			say(minecraft, name, shown -> Component.translatable(KEY + "elsewhere", shown, pos.getX(), pos.getY(),
					pos.getZ(), dim).withStyle(ChatFormatting.YELLOW));
			return;
		}
		marked = device;
		until = minecraft.level.getGameTime() + TICKS;
		long distance = Math.round(Math.sqrt(pos.distToCenterSqr(minecraft.player.position())));
		say(minecraft, name, shown -> Component.translatable(KEY + "shown", shown, distance, pos.getX(), pos.getY(),
				pos.getZ()));
	}

	/** The game draws this on one line, however narrow the window: a long name gives way to the place. */
	private static void say(Minecraft minecraft, String name, Function<Component, Component> message) {
		int rest = minecraft.font.width(message.apply(Component.empty()));
		int room = minecraft.getWindow().getGuiScaledWidth() - 2 * MARGIN - rest;
		minecraft.player.displayClientMessage(message.apply(TextFit.cut(minecraft.font, Component.literal(name), room)), true);
	}

	/** Back to nothing marked, for a new world. */
	public static void clear() {
		marked = null;
	}

	/** The block outlined now, or null. */
	@Nullable
	public static BlockPos shown() {
		var level = Minecraft.getInstance().level;
		if (marked == null || level == null) {
			return null;
		}
		return level.getGameTime() < until && marked.dimension().equals(level.dimension()) ? marked.pos() : null;
	}

	/** Called after the level is drawn, with the frame's pose stack. */
	public static void render(PoseStack poseStack) {
		BlockPos pos = shown();
		if (pos == null) {
			return;
		}
		WorldLines.draw(poseStack, (lines, pose, hidden) -> WorldLines.box(lines, pose, pos.getX(), pos.getY(),
				pos.getZ(), pos.getX(), pos.getY(), pos.getZ(), false,
				WorldLines.withAlpha(COLOR, hidden ? 0xB0 : 0xFF), 3.0F));
	}

	private DeviceMarker() {
	}
}
