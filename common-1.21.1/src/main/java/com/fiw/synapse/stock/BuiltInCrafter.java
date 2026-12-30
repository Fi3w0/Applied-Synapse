package com.fiw.synapse.stock;

import com.fiw.synapse.SavedTags;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.core.HolderLookup;
import java.util.ArrayList;
import java.util.List;

import org.jetbrains.annotations.Nullable;

import com.fiw.synapse.codec.LenientCodecs;
import com.fiw.synapse.grid.GridEnergy;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import net.minecraft.world.level.block.entity.BlockEntity;

import appeng.api.config.Actionable;
import appeng.api.networking.IGrid;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEKey;
import appeng.api.stacks.KeyCounter;
import appeng.api.storage.MEStorage;

/**
 * The Stock Keeper's own small CPU and assembler: one craft at a time, taking real time. The
 * ingredients are held here until the craft is done, and are saved and dropped with the
 * block, so a craft cut short loses nothing.
 */
final class BuiltInCrafter {
	private static final String TAG = "craft";
	private static final Codec<List<StoredContents.Entry>> ENTRIES = LenientCodecs
			.list(StoredContents.Entry.CODEC, Integer.MAX_VALUE);

	private record Job(List<StoredContents.Entry> inputs, List<StoredContents.Entry> outputs, boolean keep,
			int row, int progress, int duration) {
		static final Codec<Job> CODEC = RecordCodecBuilder.create(i -> i.group(
				ENTRIES.fieldOf("inputs").forGetter(Job::inputs),
				ENTRIES.optionalFieldOf("outputs", List.of()).forGetter(Job::outputs),
				Codec.BOOL.optionalFieldOf("keep", false).forGetter(Job::keep),
				Codec.INT.optionalFieldOf("row", -1).forGetter(Job::row),
				Codec.INT.optionalFieldOf("progress", 0).forGetter(Job::progress),
				Codec.INT.optionalFieldOf("duration", 1).forGetter(Job::duration))
				.apply(i, Job::loaded));

		/**
		 * A saved craft that no longer says what it makes gives its ingredients back, and none takes
		 * longer than a craft may take now: a broken duration would keep the ingredients for good.
		 */
		private static Job loaded(List<StoredContents.Entry> inputs, List<StoredContents.Entry> outputs,
				boolean keep, int row, int progress, int duration) {
			int ticks = Math.clamp(duration, 1, StockContent.settings.get().craftTicks());
			return new Job(inputs, outputs.isEmpty() ? inputs : outputs, keep, row, Math.clamp(progress, 0, ticks),
					ticks);
		}
	}

	private final BlockEntity owner;
	@Nullable
	private Job job;

	BuiltInCrafter(BlockEntity owner) {
		this.owner = owner;
	}

	boolean isBusy() {
		return job != null;
	}

	/**
	 * Takes the ingredients from the network and the energy, and starts. Changes nothing when
	 * either is short; what could only be taken in part goes back through {@code giveBack}.
	 */
	boolean begin(IGrid grid, IActionSource source, CraftStep step, int row, int speedCards, ItemStore giveBack) {
		if (job != null || owner.isRemoved()) {
			return false;
		}
		MEStorage network = grid.getStorageService().getInventory();
		KeyCounter needed = new KeyCounter();
		step.inputs().forEach(entry -> needed.add(entry.key(), entry.amount()));
		for (var entry : needed) {
			if (network.extract(entry.getKey(), entry.getLongValue(), Actionable.SIMULATE, source) < entry
					.getLongValue()) {
				return false;
			}
		}
		if (!GridEnergy.has(grid.getEnergyService(), energy(step))) {
			return false;
		}
		List<StoredContents.Entry> taken = new ArrayList<>();
		for (var entry : needed) {
			long got = Math.clamp(network.extract(entry.getKey(), entry.getLongValue(), Actionable.MODULATE, source),
					0, entry.getLongValue());
			if (got > 0) {
				taken.add(new StoredContents.Entry(entry.getKey(), got));
			}
			if (got < entry.getLongValue()) {
				taken.forEach(back -> giveBack.add(back.key(), back.amount()));
				return false;
			}
		}
		if (!startPaid(grid, step, row, speedCards)) {
			taken.forEach(back -> giveBack.add(back.key(), back.amount()));
			return false;
		}
		return true;
	}

	/** Starts a craft whose ingredients are already out of the network, unless taking them broke the block. */
	boolean startPaid(IGrid grid, CraftStep step, int row, int speedCards) {
		if (job != null || owner.isRemoved() || !GridEnergy.pay(grid.getEnergyService(), energy(step))) {
			return false;
		}
		job = new Job(step.inputs(), step.outputs(), step.keep(), row, 0,
				StockContent.settings.get().craftTime(speedCards));
		owner.setChanged();
		return true;
	}

	private static double energy(CraftStep step) {
		return step.units() * StockContent.settings.get().energyPerItem();
	}

	/** Works for {@code ticks}. Returns the craft when it is done, which is then forgotten. */
	@Nullable
	CraftStep advance(int ticks) {
		if (job == null) {
			return null;
		}
		int progress = job.progress() + ticks;
		if (progress < job.duration()) {
			job = new Job(job.inputs(), job.outputs(), job.keep(), job.row(), progress, job.duration());
			owner.setChanged();
			return null;
		}
		CraftStep done = new CraftStep(job.inputs(), job.outputs(), job.keep());
		job = null;
		owner.setChanged();
		return done;
	}

	/** The ingredients of the running craft. */
	List<StoredContents.Entry> held() {
		return job == null ? List.of() : job.inputs();
	}

	/** How much of a key the running craft will make. */
	long coming(AEKey key) {
		return job == null ? 0 : job.outputs().stream()
				.filter(entry -> entry.key().equals(key))
				.mapToLong(StoredContents.Entry::amount)
				.sum();
	}

	/** The rule row the running craft serves, or -1. */
	int row() {
		return job == null ? -1 : job.row();
	}

	int percent() {
		return job == null ? 0 : (int) (100L * job.progress() / Math.max(1, job.duration()));
	}

	void save(CompoundTag output, HolderLookup.Provider registries) {
		if (job != null) {
			SavedTags.write(output, registries, TAG, Job.CODEC, job);
		}
	}

	void load(CompoundTag input, HolderLookup.Provider registries) {
		job = SavedTags.read(input, registries, TAG, Job.CODEC).orElse(null);
	}

	static void discard(CompoundTag output) {
		output.remove(TAG);
	}
}
