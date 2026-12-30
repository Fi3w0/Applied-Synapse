package com.fiw.synapse.stock;

import com.fiw.synapse.SavedTags;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.core.HolderLookup;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

import com.fiw.synapse.codec.LenientCodecs;
import com.fiw.synapse.codec.SavedKeys;
import com.fiw.synapse.core.RuleOptions;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.AEKey;

/** The rules of one Stock Keeper: per row an item or fluid and how much stays loose (buckets for fluids). */
public final class StockRules {
	public static final int SIZE = 9;
	public static final int MAX_TARGET = 9_999_999;
	public static final int DEFAULT_TARGET = 64;

	private final AEKey[] keys = new AEKey[SIZE];
	private final int[] targets = new int[SIZE];
	private final RuleOptions[] options = new RuleOptions[SIZE];

	public StockRules() {
		Arrays.fill(options, RuleOptions.NONE);
	}

	/** True when no row holds a configured item or fluid. */
	public boolean isEmpty() {
		for (AEKey key : keys) {
			if (key != null) {
				return false;
			}
		}
		return true;
	}

	/** The configured item or fluid for a row, or null. */
	public AEKey key(int row) {
		return keys[row];
	}

	/** The configured item for a row, or null when empty or a fluid. */
	public AEItemKey item(int row) {
		return keys[row] instanceof AEItemKey item ? item : null;
	}

	public int target(int row) {
		return targets[row];
	}

	/** Sets or clears a row. A key that already has a row is refused. */
	public boolean setKey(int row, AEKey key) {
		if (key != null) {
			for (int other = 0; other < SIZE; other++) {
				if (other != row && key.equals(keys[other])) {
					return false;
				}
			}
		}
		// Settings belong to the key: a delete-above-maximum must not carry over to another.
		if (!Objects.equals(key, keys[row])) {
			targets[row] = key == null ? 0 : DEFAULT_TARGET;
			options[row] = RuleOptions.NONE;
		}
		keys[row] = key;
		return true;
	}

	/** Sets or clears an item row. */
	public boolean setItem(int row, AEItemKey item) {
		return setKey(row, item);
	}

	public void setTarget(int row, int target) {
		if (keys[row] != null) {
			targets[row] = Math.clamp(target, 0, MAX_TARGET);
		}
	}

	public RuleOptions options(int row) {
		return options[row];
	}

	public void setOptions(int row, RuleOptions value) {
		if (keys[row] != null) {
			options[row] = value.withMax(Math.min(value.max(), MAX_TARGET));
		}
	}

	public void save(CompoundTag output, HolderLookup.Provider registries) {
		SavedTags.write(output, registries, "rules", Snapshot.CODEC, snapshot());
	}

	/** Every row that has a rule, as a Memory Card carries them. */
	public Snapshot snapshot() {
		List<Saved> rows = new ArrayList<>();
		for (int row = 0; row < SIZE; row++) {
			if (keys[row] != null) {
				rows.add(new Saved(row, Optional.of(keys[row]), Optional.empty(), targets[row],
						options[row].flags(), options[row].max()));
			}
		}
		return new Snapshot(List.copyOf(rows));
	}

	public void load(CompoundTag input, HolderLookup.Provider registries) {
		SavedTags.read(input, registries, "rules", Snapshot.CODEC).ifPresent(this::restore);
	}

	public void restore(Snapshot snapshot) {
		restore(snapshot.rows());
	}

	private void restore(Iterable<Saved> rows) {
		for (int row = 0; row < SIZE; row++) {
			keys[row] = null;
			targets[row] = 0;
			options[row] = RuleOptions.NONE;
		}
		for (Saved saved : rows) {
			AEKey resolved = saved.key().orElse(saved.legacyItem().orElse(null));
			if (resolved != null && saved.row() >= 0 && saved.row() < SIZE && setKey(saved.row(), resolved)) {
				setTarget(saved.row(), saved.target());
				setOptions(saved.row(), RuleOptions.of(saved.flags(), saved.max()));
			}
		}
	}

	/** The rules of a keeper, copied. */
	public record Snapshot(List<Saved> rows) {
		public static final Codec<Snapshot> CODEC = LenientCodecs.list(Saved.CODEC, SIZE)
				.xmap(Snapshot::new, Snapshot::rows);
		public static final StreamCodec<RegistryFriendlyByteBuf, Snapshot> STREAM_CODEC = ByteBufCodecs
				.fromCodecWithRegistries(CODEC);
	}

	public record Saved(int row, Optional<AEKey> key, Optional<AEItemKey> legacyItem, int target, int flags, int max) {
		static final Codec<Saved> CODEC = RecordCodecBuilder.create(i -> i.group(
				Codec.INT.fieldOf("row").forGetter(Saved::row),
				SavedKeys.KEY.optionalFieldOf("key").forGetter(Saved::key),
				AEItemKey.CODEC.optionalFieldOf("item").forGetter(Saved::legacyItem),
				Codec.INT.fieldOf("target").forGetter(Saved::target),
				Codec.INT.optionalFieldOf("flags", 0).forGetter(Saved::flags),
				Codec.INT.optionalFieldOf("max", 0).forGetter(Saved::max))
				.apply(i, Saved::new));
	}
}
