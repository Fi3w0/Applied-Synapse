package com.fiw.synapse.client.scanner;

import java.util.List;

import org.jetbrains.annotations.Nullable;

import com.fiw.synapse.client.WorldLines;
import com.fiw.synapse.core.scanner.ProblemBox;
import com.fiw.synapse.core.scanner.ProblemKind;
import com.fiw.synapse.scanner.NetworkScannerItem;
import com.fiw.synapse.scanner.ScannerOutlinesPayload;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;

import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.level.Level;

/**
 * Draws the Network Scanner's outlines while a scanner is held. Each problem is a box in its
 * kind's colour: bright where it can be seen, dimmer where blocks hide it (AE2's own
 * lines-behind-blocks render type). Devices in unloaded chunks get a cross on the top and
 * bottom faces so they read as "missing" even in grey.
 */
public final class ScannerOutlines {
	private static final float FRONT_WIDTH = 3.0F;
	private static final float BEHIND_WIDTH = 2.0F;
	private static final int BEHIND_ALPHA = 0x90;

	private static List<ProblemBox> boxes = List.of();
	@Nullable
	private static ResourceKey<Level> dimension;
	private static long until;

	private ScannerOutlines() {
	}

	public static void receive(ScannerOutlinesPayload payload) {
		var level = Minecraft.getInstance().level;
		boxes = payload.boxes();
		dimension = level == null ? null : level.dimension();
		until = level == null ? 0 : level.getGameTime() + payload.validTicks();
	}

	/** Back to no outlines, for a new world. */
	public static void clear() {
		boxes = List.of();
	}

	/** Collect the problem boxes while the client level is available. */
	public static void extract(java.util.List<WorldLines.Pass> passes) {
		Minecraft minecraft = Minecraft.getInstance();
		if (minecraft.player == null || !holdingScanner(minecraft)) {
			return;
		}
		List<ProblemBox> shown = shown();
		if (!shown.isEmpty()) {
			passes.add((lines, pose, hidden) -> draw(shown, lines, pose, hidden));
		}
	}

	/** What a held scanner outlines now. */
	public static List<ProblemBox> shown() {
		var level = Minecraft.getInstance().level;
		return level == null || level.dimension() != dimension || level.getGameTime() > until ? List.of() : boxes;
	}

	private static void draw(List<ProblemBox> shown, VertexConsumer lines, PoseStack.Pose pose, boolean hidden) {
		for (ProblemBox box : shown) {
			WorldLines.box(lines, pose, box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ(),
					box.kind() == ProblemKind.UNLOADED,
					WorldLines.withAlpha(box.kind().color(), hidden ? BEHIND_ALPHA : 0xFF),
					hidden ? BEHIND_WIDTH : FRONT_WIDTH);
		}
	}

	private static boolean holdingScanner(Minecraft minecraft) {
		for (InteractionHand hand : InteractionHand.values()) {
			if (minecraft.player.getItemInHand(hand).getItem() instanceof NetworkScannerItem) {
				return true;
			}
		}
		return false;
	}
}
