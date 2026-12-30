package com.fiw.synapse.client.holo;

import java.util.Arrays;
import java.util.Objects;

import com.fiw.synapse.holo.HoloTerminalBlockEntity;

import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.locale.Language;
import net.minecraft.world.phys.Vec3;

import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.AEKey;

/** History belongs to the terminal, since the renderer reuses its state across terminals. */
final class HoloMotion {
	private static final int SIZE = HoloTerminalBlockEntity.PREVIEW_SLOTS;
	private static final double CLOSE_DIST_SQ = 12;
	private static final double FAR_DIST_SQ = 36;
	/** Minimum squared off-axis ratio where a 1/16-block flat item edge projects near 1 px at 1080p. */
	private static final double EDGE_ANGLE_THRESHOLD = 0.012;

	private final CoreProjection projection;
	final AEKey[] keys = new AEKey[SIZE];
	private final double[] changed = new double[SIZE];
	final HoloItemMesh[] baked = new HoloItemMesh[SIZE];
	final HoloDraw draw;
	private Language language;
	private BakedModel missingModel;
	private int types = -1;
	private double last = Double.NaN;
	private float open;
	private boolean powered;
	int shownTypes;

	HoloMotion(CoreProjection projection) {
		this.projection = projection;
		draw = new HoloDraw(projection, this);
	}

	void extract(HoloTerminalBlockEntity terminal, HoloRenderState state, float partial, Vec3 camera) {
		var level = terminal.getLevel();
		var client = Minecraft.getInstance();
		double now = level.getGameTime() + (double) partial;
		boolean still = client.options.screenEffectScale().get() == 0;
		if (Double.isNaN(last) || powered != state.active) {
			last = now;
			powered = state.active;
		}
		float step = still ? 1 : (float) Math.max(0, now - last) / 14;
		open = com.fiw.synapse.Numbers.clamp(open + (powered ? step : -step), 0, 1);
		last = now;
		state.active = open > 0;
		state.draw = draw;
		draw.open = open * open * (3 - 2 * open);
		if (!state.active) {
			return;
		}
		var pos = terminal.getBlockPos();
		double dx = camera.x - (pos.getX() + .5);
		double dy = camera.y - (pos.getY() + 1);
		double dz = camera.z - (pos.getZ() + .5);
		double distSq = dx * dx + dy * dy + dz * dz;
		draw.far = distSq > FAR_DIST_SQ;
		double perpSq = switch (state.facing.getAxis()) {
			case Z -> dx * dx + dy * dy;
			case X -> dz * dz + dy * dy;
			default -> distSq;
		};
		draw.flatEdges = !draw.far && (distSq <= CLOSE_DIST_SQ || perpSq > EDGE_ANGLE_THRESHOLD * distSq * distSq);
		draw.time = still ? 0 : (float) (now % 24000);
		Language currentLanguage = Language.getInstance();
		BakedModel currentMissing = client.getModelManager().getMissingModel();
		boolean reloaded = language != currentLanguage || missingModel != currentMissing;
		if (powered) {
			draw.locked = state.lockdown;
			shownTypes = terminal.totalTypes();
		} else {
			// A power loss clears the synced keys. Keep the last frame for the fold.
			if (reloaded) {
				Arrays.fill(baked, null);
				language = currentLanguage;
				missingModel = currentMissing;
			}
			state.lockdown = draw.locked;
			return;
		}
		draw.flash = still || client.options.hideLightningFlash().get() ? 0 : HoloDraw.sin(draw.time * 2.4f);
		var preview = terminal.preview();
		for (int i = 0; i < SIZE; i++) {
			AEKey key = i < preview.size() && !state.lockdown ? preview.get(i) : null;
			boolean different = !Objects.equals(key, keys[i]);
			// Only the type count and ranked keys cross the wire.
			if (types >= 0 && (different || types != terminal.totalTypes())) {
				changed[i] = now;
			}
			double age = now - changed[i];
			draw.pulse[i] = still || age >= 10 ? 1 : 1 + .18f * HoloDraw.sin(age * Math.PI / 10);
			keys[i] = key;
			int seed = (int) pos.asLong() + i;
			if (key instanceof AEItemKey item) {
				if (different || reloaded || baked[i] == null) {
					baked[i] = projection.items.get(item, level, seed);
				}
			} else {
				baked[i] = null;
			}
		}
		language = currentLanguage;
		missingModel = currentMissing;
		types = terminal.totalTypes();
	}
}
