package com.fiw.synapse.farming;

import com.fiw.synapse.SavedTags;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.core.HolderLookup;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import org.jetbrains.annotations.Nullable;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;

/**
 * What is left of the tree a Harvesting Plane is felling, one block at a time. It is saved, so a restart
 * does not leave half a tree.
 */
final class FelledTree {
	private static final Codec<List<BlockPos>> BLOCKS = BlockPos.CODEC.listOf();
	private static final Codec<Block> LOG = BuiltInRegistries.BLOCK.byNameCodec();

	private static final int MOST_WAITING = 16;
	private static final int LOOK_INTERVAL = 100;

	/** What is left of a tree in chunks that are not loaded. */
	private record Rest(List<BlockPos> blocks, Optional<Block> log, boolean taken) {
		private static final Codec<List<Rest>> LIST = RecordCodecBuilder.<Rest>create(i -> i.group(
				BLOCKS.fieldOf("blocks").forGetter(Rest::blocks),
				LOG.optionalFieldOf("log").forGetter(Rest::log),
				Codec.BOOL.fieldOf("taken").forGetter(Rest::taken)).apply(i, Rest::new)).listOf();
	}

	private final Runnable onChange;
	private final List<Rest> waiting = new ArrayList<>();
	private long nextLook;
	private final List<BlockPos> blocks = new ArrayList<>();
	@Nullable
	private Block log;
	/** Whether the plane took a block of this tree. */
	private boolean taken;
	/** Where the tree is, or null for one saved before this was. */
	@Nullable
	private ResourceKey<Level> dimension;

	FelledTree(Runnable onChange) {
		this.onChange = onChange;
	}

	boolean isEmpty() {
		return blocks.isEmpty() && waiting.isEmpty();
	}

	/** Tells once that a tree is gone. Its last leaves may have decayed before the plane got to them. */
	boolean finished() {
		boolean finished = taken && blocks.isEmpty();
		if (finished) {
			taken = false;
		}
		return finished;
	}

	boolean contains(BlockPos pos) {
		if (blocks.contains(pos)) {
			return true;
		}
		// The ring asks this of every plane for each look: no stream, no iterator.
		for (int i = 0; i < waiting.size(); i++) {
			if (waiting.get(i).blocks().contains(pos)) {
				return true;
			}
		}
		return false;
	}

	/** What is left of the last tree is in chunks that are not loaded: it waits until they are. */
	void start(ServerLevel level, List<BlockPos> scanned, Block log) {
		putAside();
		blocks.addAll(scanned);
		taken = false;
		this.log = log;
		dimension = level.dimension();
		onChange.run();
	}

	/** Copied with its data into another dimension, the plane is no longer at that tree. */
	void isIn(ServerLevel level) {
		if (dimension != null && dimension != level.dimension()) {
			abandon();
		}
	}

	private void putAside() {
		if (!blocks.isEmpty()) {
			waiting.add(new Rest(List.copyOf(blocks), Optional.ofNullable(log), taken));
			blocks.clear();
			if (waiting.size() > MOST_WAITING) {
				waiting.remove(0);
			}
		}
	}

	/** Goes on with a tree whose chunk is loaded again. Looks only now and then. */
	private boolean resume(ServerLevel level) {
		long now = level.getGameTime();
		if (waiting.isEmpty() || now < nextLook && nextLook - now <= LOOK_INTERVAL) {
			return false;
		}
		nextLook = now + LOOK_INTERVAL;
		for (int i = 0; i < waiting.size(); i++) {
			Rest rest = waiting.get(i);
			if (rest.blocks().stream().anyMatch(pos -> BlockTaker.isSafeToMutate(level, pos))) {
				waiting.remove(i);
				putAside();
				blocks.addAll(rest.blocks());
				log = rest.log().orElse(null);
				taken = rest.taken();
				onChange.run();
				return true;
			}
		}
		return false;
	}

	void abandon() {
		if (!isEmpty()) {
			waiting.clear();
			blocks.clear();
			log = null;
			taken = false;
			onChange.run();
		}
	}

	/**
	 * Takes the next block, checking again that it is still part of the same tree. Blocks in
	 * chunks that are not loaded stay queued. Refused when nothing is in reach.
	 */
	BlockTaker.Result fell(ServerLevel level, BlockTaker taker) {
		var result = fellNext(level, taker);
		// The end of a tree is told before another one is taken up.
		boolean ended = taken && blocks.isEmpty();
		return result == BlockTaker.Result.REFUSED && !ended && resume(level) ? fellNext(level, taker) : result;
	}

	private BlockTaker.Result fellNext(ServerLevel level, BlockTaker taker) {
		int next = 0;
		while (next < blocks.size()) {
			BlockPos pos = blocks.get(next);
			if (!BlockTaker.isSafeToMutate(level, pos)) {
				next++;
				continue;
			}
			var result = belongs(level.getBlockState(pos)) ? taker.breakBlock(pos) : BlockTaker.Result.REFUSED;
			if (result.waits()) {
				return result;
			}
			drop(next);
			if (result == BlockTaker.Result.TAKEN) {
				taken = true;
				return result;
			}
		}
		return BlockTaker.Result.REFUSED;
	}

	private void drop(int index) {
		blocks.remove(index);
		if (blocks.isEmpty()) {
			log = null;
		}
		onChange.run();
	}

	private boolean belongs(BlockState state) {
		if (log != null) {
			return state.is(log) && TreeScanner.isTreeLog(state) || TreeScanner.isCanopy(state, log);
		}
		return TreeScanner.isTreeLog(state)
				|| state.getBlock() instanceof LeavesBlock && !state.getValue(LeavesBlock.PERSISTENT)
						&& !state.is(FarmingContent.DENIED);
	}

	/** @param plane where the plane is now: moved with its data (Spatial IO, a schematic) it is no longer at that tree */
	void read(CompoundTag input, HolderLookup.Provider registries, BlockPos plane) {
		blocks.clear();
		waiting.clear();
		dimension = null;
		log = null;
		taken = false;
		if (SavedTags.read(input, registries, "tree_from", BlockPos.CODEC).orElse(plane).equals(plane)) {
			SavedTags.read(input, registries, "tree", BLOCKS).ifPresent(blocks::addAll);
			SavedTags.read(input, registries, "tree_waiting", Rest.LIST).ifPresent(waiting::addAll);
		}
		dimension = SavedTags.read(input, registries, "tree_in", Level.RESOURCE_KEY_CODEC).orElse(null);
		if (!blocks.isEmpty()) {
			log = SavedTags.read(input, registries, "tree_log", LOG).orElse(null);
			taken = input.getBoolean("tree_taken");
		}
	}

	void write(CompoundTag output, HolderLookup.Provider registries, BlockPos plane) {
		SavedTags.write(output, registries, "tree", BLOCKS, List.copyOf(blocks));
		if (!isEmpty()) {
			SavedTags.write(output, registries, "tree_from", BlockPos.CODEC, plane);
			SavedTags.write(output, registries, "tree_in", Level.RESOURCE_KEY_CODEC, dimension);
		}
		if (!waiting.isEmpty()) {
			SavedTags.write(output, registries, "tree_waiting", Rest.LIST, List.copyOf(waiting));
		}
		if (!blocks.isEmpty()) {
			SavedTags.write(output, registries, "tree_log", LOG, log);
			if (taken) {
				output.putBoolean("tree_taken", true);
			}
		}
	}
}
