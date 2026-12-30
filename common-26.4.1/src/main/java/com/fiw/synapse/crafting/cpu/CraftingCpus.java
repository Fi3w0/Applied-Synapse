package com.fiw.synapse.crafting.cpu;

import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.BiFunction;
import java.util.function.Predicate;

import org.jetbrains.annotations.Nullable;

import com.fiw.synapse.AppliedSynapse;
import com.fiw.synapse.core.StallTracker;

import appeng.api.networking.IGrid;
import appeng.api.networking.crafting.CraftingJobStatus;
import appeng.api.networking.crafting.ICraftingCPU;
import appeng.api.stacks.AEKey;
import appeng.api.stacks.GenericStack;

/**
 * What the watchdog, the queue, the Network Scanner and the map ask about a crafting CPU beyond
 * AE2's public API. A CPU no reader knows gives the empty answer, so a stall still shows through
 * its progress alone. The loader module adds the readers for other mods.
 */
public final class CraftingCpus {
	private static final List<CpuReader> READERS = new CopyOnWriteArrayList<>(List.of(new Ae2CpuReader()));

	public static void add(CpuReader reader) {
		READERS.add(reader);
	}

	public static Set<AEKey> waitingFor(ICraftingCPU cpu) {
		return ask(cpu, CpuReader::waitingFor, Set.of());
	}

	/**
	 * The running job's crafting id, new for every job: tells a replacement job on the same CPU
	 * from the old one even when output, count and progress match.
	 */
	@Nullable
	public static Object jobId(ICraftingCPU cpu) {
		return ask(cpu, CpuReader::jobId, null);
	}

	/** Tells one job from the next also on a CPU no reader knows, unless both make the same amount of the same thing. */
	private record JobKey(@Nullable Object id, GenericStack crafting, long totalItems) {
	}

	/** Every running job that {@code wanted} accepts, as a {@link StallTracker} looks at it. Empty without one. */
	public static Map<ICraftingCPU, StallTracker.Snapshot<AEKey>> jobs(IGrid grid, Predicate<CraftingJobStatus> wanted) {
		Map<ICraftingCPU, StallTracker.Snapshot<AEKey>> jobs = null;
		for (ICraftingCPU cpu : grid.getCraftingService().getCpus()) {
			CraftingJobStatus status = cpu.getJobStatus();
			if (status == null || !wanted.test(status)) {
				continue;
			}
			if (jobs == null) {
				jobs = new HashMap<>();
			}
			jobs.put(cpu, snapshot(cpu, status));
		}
		return jobs == null ? Map.of() : jobs;
	}

	public static StallTracker.Snapshot<AEKey> snapshot(ICraftingCPU cpu, CraftingJobStatus status) {
		return new StallTracker.Snapshot<>(status.progress(), waitingFor(cpu), paused(cpu, status),
				new JobKey(jobId(cpu), status.crafting(), status.totalItems()), status.elapsedTimeNanos());
	}

	/** The one of these to name when there is room for one: always the same, whatever order they come in. */
	public static Optional<AEKey> firstOf(Set<AEKey> keys) {
		return keys.stream().min(Comparator.comparing(key -> key.getId().toString()));
	}

	public static boolean paused(ICraftingCPU cpu, CraftingJobStatus status) {
		return status.suspended() || ask(cpu, CpuReader::paused, false);
	}

	@Nullable
	public static CpuReader.Place place(ICraftingCPU cpu) {
		return ask(cpu, CpuReader::place, null);
	}

	/** The same object for every CPU that is a part of the same multiblock, see {@link CpuReader#computer}. */
	public static Object computer(ICraftingCPU cpu) {
		return ask(cpu, CpuReader::computer, cpu);
	}

	private static <T> T ask(ICraftingCPU cpu, BiFunction<CpuReader, ICraftingCPU, T> question, T unknown) {
		for (CpuReader reader : READERS) {
			try {
				if (reader.reads(cpu)) {
					return question.apply(reader, cpu);
				}
			} catch (LinkageError e) {
				// A build of AE2 or the add-on that moved these internals: go on without them.
				READERS.remove(reader);
				AppliedSynapse.LOGGER.warn("Cannot read crafting CPUs with {} in this build: {}",
						reader.getClass().getSimpleName(), e.toString());
			}
		}
		return unknown;
	}

	private CraftingCpus() {
	}
}
