package com.fiw.synapse.terminal;

import java.util.ArrayList;
import java.util.List;

import org.jetbrains.annotations.Nullable;

import com.fiw.synapse.core.Saturated;
import com.fiw.synapse.core.emitter.EmitterKind;
import com.fiw.synapse.emitter.AnalogLevelEmitterPart;
import com.fiw.synapse.emitter.BoundedEmitter;
import com.fiw.synapse.grid.GridParts;
import com.fiw.synapse.grid.PartTarget;

import net.minecraft.server.MinecraftServer;

import appeng.api.networking.IGrid;
import appeng.api.stacks.AEKey;
import appeng.parts.AEBasePart;
import appeng.parts.automation.AbstractLevelEmitterPart;
import appeng.parts.automation.EnergyLevelEmitterPart;
import appeng.parts.automation.StorageLevelEmitterPart;
import appeng.parts.networking.CablePart;

/** Server-side discovery and editing of level emitters across all dimensions of one ME network. */
public final class EmitterCollector {
	private EmitterCollector() {
	}

	/** Collects every supported level emitter on {@code grid} across all loaded dimensions. */
	public static List<EmitterEntry> collect(IGrid grid) {
		List<EmitterEntry> rows = new ArrayList<>();
		GridParts.each(grid, EmitterCollector::mayEmit, node -> {
			if (node.getOwner() instanceof AEBasePart part && PartTarget.isPlaced(part)) {
				add(part, rows);
			}
		});
		return EmitterEntry.sorted(rows);
	}

	/** Any part but a cable: another mod's emitter can only be told by the part itself. */
	private static boolean mayEmit(Class<?> type) {
		return AEBasePart.class.isAssignableFrom(type) && !CablePart.class.isAssignableFrom(type);
	}

	private static void add(AEBasePart part, List<EmitterEntry> rows) {
		BoundedEmitter bounded = bounded(part);
		if (bounded != null) {
			rows.add(row(part, part instanceof AnalogLevelEmitterPart ? EmitterKind.ANALOG : EmitterKind.THRESHOLD,
					bounded.watchedKey(), bounded.lower(), bounded.upper()));
		} else if (part instanceof StorageLevelEmitterPart emitter) {
			rows.add(row(part, EmitterKind.STORAGE, emitter.getConfig().getKey(0), emitter.getReportingValue(), 0));
		} else if (part instanceof EnergyLevelEmitterPart emitter) {
			rows.add(row(part, EmitterKind.ENERGY, null, emitter.getReportingValue(), 0));
		}
	}

	private static EmitterEntry row(AEBasePart part, EmitterKind kind, @Nullable AEKey watched, long threshold,
			long upper) {
		return new EmitterEntry(PartTarget.of(part), kind, part.getPartItem().asItem(), PartTarget.customName(part), watched,
				threshold, upper, part.isProvidingStrongPower(), PartTarget.isActive(part));
	}

	/** Renames a level emitter on {@code grid}. Empty text clears the custom name. */
	public static boolean rename(IGrid grid, MinecraftServer server, PartTarget target, String rawName) {
		AEBasePart part = find(grid, server, target);
		if (part == null) {
			return false;
		}
		PartTarget.rename(part, rawName);
		return true;
	}

	/**
	 * Sets the threshold of one emitter, or the bounds of one that has two, where
	 * {@link EmitterEditPayload#KEEP} leaves a bound as it is.
	 */
	public static boolean setThreshold(IGrid grid, MinecraftServer server, PartTarget target, long threshold, long upper) {
		AEBasePart part = find(grid, server, target);
		BoundedEmitter bounded = part == null ? null : bounded(part);
		if (bounded == null) {
			return threshold != EmitterEditPayload.KEEP && set(part, threshold, upper);
		}
		return set(part, threshold == EmitterEditPayload.KEEP ? bounded.lower() : threshold,
				upper == EmitterEditPayload.KEEP ? bounded.upper() : upper);
	}

	/**
	 * Sets one threshold on all these emitters and returns how many changed. On one with
	 * two bounds it is the upper one, and the lower is moved down when it lies above. The number is in
	 * the unit each of them shows: buckets for one that watches a fluid.
	 */
	public static int bulkSetThreshold(IGrid grid, MinecraftServer server, List<PartTarget> targets, long units) {
		int changed = 0;
		for (PartTarget target : targets) {
			AEBasePart part = find(grid, server, target);
			BoundedEmitter bounded = part == null ? null : bounded(part);
			AEKey watched = bounded != null ? bounded.watchedKey()
					: part instanceof StorageLevelEmitterPart emitter ? emitter.getConfig().getKey(0) : null;
			long threshold = Math.max(0, units);
			if (watched != null) {
				threshold = Saturated.times(threshold, watched.getAmountPerUnit());
			}
			long lower = bounded != null ? Math.min(bounded.lower(), threshold) : threshold;
			if (set(part, lower, threshold)) {
				changed++;
			}
		}
		return changed;
	}

	private static boolean set(@Nullable AEBasePart part, long threshold, long upper) {
		BoundedEmitter bounded = part == null ? null : bounded(part);
		if (bounded != null) {
			bounded.setBounds(threshold, upper);
		} else if (part instanceof AbstractLevelEmitterPart emitter) {
			emitter.setReportingValue(Math.max(0, threshold));
		} else {
			return false;
		}
		// Neither AE2's nor ExtendedAE's emitter does it for a new threshold.
		part.getHost().markForSave();
		return true;
	}

	@Nullable
	private static AEBasePart find(IGrid grid, MinecraftServer server, PartTarget target) {
		AEBasePart part = target.find(grid, server, AEBasePart.class);
		return part instanceof StorageLevelEmitterPart || part instanceof EnergyLevelEmitterPart
				|| part != null && bounded(part) != null ? part : null;
	}

	@Nullable
	private static BoundedEmitter bounded(AEBasePart part) {
		if (part instanceof BoundedEmitter ours) {
			return ours;
		}
		for (var finder : TerminalContent.OTHER_EMITTERS) {
			BoundedEmitter found = finder.apply(part);
			if (found != null) {
				return found;
			}
		}
		return null;
	}
}
