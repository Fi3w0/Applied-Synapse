package com.fiw.synapse.scanner;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import com.fiw.synapse.core.scanner.ProblemBox;
import com.fiw.synapse.core.scanner.ProblemKind;
import com.fiw.synapse.core.scanner.ProblemList;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.TextColor;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** The chat report of a scan, shared by the scanner's right click and {@code /synapse problems}. */
public final class ScannerReport {
	/** Problems listed one per line; the rest are only counted. */
	public static final int MAX_LINES = 10;

	private ScannerReport() {
	}

	public static List<Component> lines(ProblemCollector.Scan scan, ResourceKey<Level> dimension, Vec3 from) {
		List<Component> lines = new ArrayList<>();
		if (!scan.powered()) {
			lines.add(Component.translatable("scanner.applied_synapse.no_power").withStyle(ChatFormatting.RED));
		}
		List<Problem> problems = ProblemList.byUrgency(scan.problems(), Problem::box, from.x, from.y, from.z);
		if (problems.isEmpty()) {
			if (!scan.powered()) {
				// Most checks need power: nothing found does not mean nothing wrong.
				return lines;
			}
			lines.add(Component.translatable("scanner.applied_synapse.none").withStyle(ChatFormatting.GREEN));
			return lines;
		}
		lines.add(header(ProblemList.counts(problems, Problem::box), problems.size()));
		for (Problem problem : problems.subList(0, Math.min(MAX_LINES, problems.size()))) {
			lines.add(line(problem, dimension));
		}
		if (problems.size() > MAX_LINES) {
			lines.add(Component.translatable("scanner.applied_synapse.more", problems.size() - MAX_LINES)
					.withStyle(ChatFormatting.GRAY));
		}
		return lines;
	}

	private static Component header(Map<ProblemKind, Integer> counts, int total) {
		MutableComponent summary = Component.empty();
		boolean first = true;
		for (var entry : counts.entrySet()) {
			if (!first) {
				summary.append(Component.literal(", ").withStyle(ChatFormatting.GRAY));
			}
			first = false;
			summary.append(Component.literal(entry.getValue() + " ").withStyle(ChatFormatting.WHITE))
					.append(kindName(entry.getKey()));
		}
		return Component.translatable("scanner.applied_synapse.header", total, summary)
				.withStyle(ChatFormatting.AQUA);
	}

	private static Component line(Problem problem, ResourceKey<Level> viewer) {
		ProblemBox box = problem.box();
		MutableComponent line = Component.literal(" ").append(kindName(box.kind()))
				.append(Component.literal(": ").withStyle(ChatFormatting.GRAY))
				.append(problem.device().copy().withStyle(ChatFormatting.WHITE))
				.append((problem.dimension().equals(viewer)
						? Component.translatable("scanner.applied_synapse.at", box.minX(), box.minY(), box.minZ())
						: Component.translatable("scanner.applied_synapse.at_dimension", box.minX(), box.minY(),
								box.minZ(), problem.dimension().identifier().toString()))
						.withStyle(ChatFormatting.GRAY));
		if (!problem.detail().getString().isEmpty()) {
			line.append(Component.literal(" - ").withStyle(ChatFormatting.DARK_GRAY))
					.append(problem.detail().copy().withStyle(ChatFormatting.GRAY));
		}
		return line;
	}

	public static MutableComponent kindName(ProblemKind kind) {
		return Component.translatable("scanner.applied_synapse.problem." + kind.key())
				.withStyle(style -> style.withColor(TextColor.fromRgb(kind.color() & 0xFFFFFF)));
	}
}
