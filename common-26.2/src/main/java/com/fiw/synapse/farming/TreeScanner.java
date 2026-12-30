package com.fiw.synapse.farming;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import com.fiw.synapse.core.HarvestSettings;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockItemTags;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Collects a tree from one of its logs: logs of the same kind at or above the start, plus natural
 * leaves. Logs without natural leaves are a building, not a tree. Never loads chunks.
 */
final class TreeScanner {
	/** Horizontal reach from the start log. */
	private static final int MAX_SPREAD = 8;
	private static final int MAX_LEAF_STEPS = 6;
	/** Nether fungi have no leaves; their wart blocks count instead, close to the stem only. */
	private static final int MAX_WART_STEPS = 4;
	/** Stripped logs/woods and 6-sided crafted bark woods are player builds, never natural trees. */
	private static final TagKey<Block> STRIPPED_LOGS = TagKey.create(Registries.BLOCK,
			Identifier.fromNamespaceAndPath("c", "stripped_logs"));
	private static final TagKey<Block> STRIPPED_WOODS = TagKey.create(Registries.BLOCK,
			Identifier.fromNamespaceAndPath("c", "stripped_woods"));
	private static final TagKey<Block> NATURAL_WOODS = TagKey.create(Registries.BLOCK,
			Identifier.fromNamespaceAndPath("c", "natural_woods"));

	/**
	 * Logs from the top down, then leaves; empty when this is not a tree. The logs of anything
	 * turned down go into {@code rejected}, so one pass walks a log building only once.
	 */
	static List<BlockPos> scan(ServerLevel level, BlockPos start, HarvestSettings settings,
			Set<BlockPos> rejected) {
		BlockState first = level.getBlockState(start);
		if (!isTreeLog(first) || !BlockTaker.isSafeToMutate(level, start)) {
			return List.of();
		}
		Block log = first.getBlock();
		List<BlockPos> logs = new ArrayList<>(List.of(start.immutable()));
		Set<BlockPos> seen = new HashSet<>(logs);
		Set<BlockPos> touching = new HashSet<>();
		for (int i = 0; i < logs.size(); i++) {
			for (BlockPos next : BlockPos.betweenClosed(logs.get(i).offset(-1, -1, -1),
					logs.get(i).offset(1, 1, 1))) {
				// Above the top of the world nothing grows; it counts as not loaded, which is no reason to stop.
				if (next.getY() < start.getY() || level.isOutsideBuildHeight(next)) {
					continue;
				}
				if (!level.isLoaded(next)) {
					// Connected structure touches an unloaded chunk: do not guess or load it.
					rejected.addAll(logs);
					return List.of();
				}
				BlockState state = level.getBlockState(next);
				if (state.is(log)) {
					// A connected log structure extending past MAX_SPREAD is a build, not a tree.
					if (Math.abs(next.getX() - start.getX()) > MAX_SPREAD
							|| Math.abs(next.getZ() - start.getZ()) > MAX_SPREAD
							|| !BlockTaker.isSafeToMutate(level, next)) {
						rejected.addAll(logs);
						return List.of();
					}
					if (seen.add(next.immutable())) {
						logs.add(next.immutable());
						if (logs.size() > settings.maxTreeLogs()) {
							rejected.addAll(logs);
							return List.of();
						}
					}
				} else if (Math.abs(next.getX() - start.getX()) <= MAX_SPREAD
						&& Math.abs(next.getZ() - start.getZ()) <= MAX_SPREAD
						&& isCanopy(state, log)) {
					touching.add(next.immutable());
				}
			}
		}
		if (touching.size() < settings.minTreeLeaves()) {
			rejected.addAll(logs);
			return List.of();
		}
		logs.sort(Comparator.comparingInt((BlockPos pos) -> pos.getY()).reversed());
		if (settings.breakLeaves()) {
			logs.addAll(leaves(level, logs, log));
		}
		return logs;
	}

	/** Walks outwards from the logs, following the leaves' own distance to a log. */
	private static List<BlockPos> leaves(ServerLevel level, List<BlockPos> logs, Block log) {
		List<BlockPos> result = new ArrayList<>();
		Set<BlockPos> seen = new HashSet<>(logs);
		ArrayDeque<BlockPos> frontier = new ArrayDeque<>(logs);
		boolean fungus = isFungus(log);
		int steps = fungus ? MAX_WART_STEPS : MAX_LEAF_STEPS;
		for (int step = 1; step <= steps && !frontier.isEmpty(); step++) {
			for (int left = frontier.size(); left > 0; left--) {
				BlockPos from = frontier.removeFirst();
				for (Direction side : Direction.values()) {
					BlockPos next = from.relative(side);
					if (!BlockTaker.isSafeToMutate(level, next) || seen.contains(next)) {
						continue;
					}
					BlockState state = level.getBlockState(next);
					if (isCanopy(state, log) && (fungus || state.getValue(LeavesBlock.DISTANCE) == step)) {
						seen.add(next);
						frontier.add(next);
						result.add(next);
					}
				}
			}
		}
		return result;
	}

	static boolean isTreeLog(BlockState state) {
		return state.is(BlockTags.LOGS) && !state.is(FarmingContent.DENIED)
				&& !state.is(STRIPPED_LOGS) && !state.is(STRIPPED_WOODS) && !state.is(NATURAL_WOODS);
	}

	/** Leaves a player placed are persistent and are never taken; wart blocks match their stem. */
	static boolean isCanopy(BlockState state, Block log) {
		if (state.is(FarmingContent.DENIED)) {
			return false;
		}
		if (isFungus(log)) {
			BlockState logState = log.defaultBlockState();
			if (logState.is(BlockItemTags.CRIMSON_STEMS.block())) {
				return state.is(Blocks.NETHER_WART_BLOCK);
			}
			if (logState.is(BlockItemTags.WARPED_STEMS.block())) {
				return state.is(Blocks.WARPED_WART_BLOCK);
			}
			return state.is(BlockTags.WART_BLOCKS);
		}
		return state.getBlock() instanceof LeavesBlock && !state.getValue(LeavesBlock.PERSISTENT);
	}

	private static boolean isFungus(Block log) {
		BlockState state = log.defaultBlockState();
		return state.is(BlockItemTags.CRIMSON_STEMS.block()) || state.is(BlockItemTags.WARPED_STEMS.block());
	}

	private TreeScanner() {
	}
}
