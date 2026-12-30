package com.fiw.synapse.farming;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import com.fiw.synapse.grid.GridEnergy;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.SweetBerryBushBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

import appeng.api.config.Actionable;
import appeng.api.networking.IGrid;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEItemKey;
import appeng.api.storage.StorageHelper;
import appeng.parts.automation.ItemPickupStrategy;
import appeng.util.Platform;

/** Takes one block into the network, only if the energy, room and permission are all there. */
final class BlockTaker {
	enum Result {
		TAKEN,
		/** Not ours to take: protected, unbreakable or changed. */
		REFUSED,
		/** The network is out of energy; try again later. */
		NO_POWER,
		/** The network has no room for what the block gives; try again later. */
		NO_ROOM;

		boolean waits() {
			return this == NO_POWER || this == NO_ROOM;
		}
	}

	private final ServerLevel level;
	private final IGrid grid;
	private final IActionSource source;
	private final Player player;
	private final double energy;

	BlockTaker(ServerLevel level, IGrid grid, IActionSource source, UUID owner, double energy) {
		this.level = level;
		this.grid = grid;
		this.source = source;
		this.player = Platform.getFakePlayer(level, owner);
		this.energy = energy;
	}

	/** Breaks the block and stores its loot. */
	Result breakBlock(BlockPos pos) {
		return take(pos, false, false);
	}

	/**
	 * Takes a ripe plant: with a right click if that picks it, such as tomatoes, and else by breaking it. With
	 * {@code replant} the young plant goes back then, paid with one seed from the drops, or from the network
	 * when the drops have none. A plant that would give nothing is not ready yet and stays.
	 */
	Result harvest(BlockPos pos, boolean replant) {
		return take(pos, true, replant);
	}

	private Result take(BlockPos pos, boolean pickFirst, boolean replant) {
		if (!isSafeToMutate(level, pos)) {
			return Result.REFUSED;
		}
		BlockState state = level.getBlockState(pos);
		if (!allowed(pos, state) || state.getDestroySpeed(level, pos) < 0) {
			return Result.REFUSED;
		}
		List<ItemStack> drops = Block.getDrops(state, level, pos, level.getBlockEntity(pos), player,
				ItemStack.EMPTY);
		Replanting again = replant ? Replanting.of(level, pos, state) : null;
		AEItemKey replantSeed = again != null && again.planted().canSurvive(level, pos)
				? AEItemKey.of(again.seed())
				: null;
		Map<AEItemKey, Long> totals = new LinkedHashMap<>();
		for (ItemStack stack : drops) {
			if (stack.isEmpty()) {
				continue;
			}
			AEItemKey key = AEItemKey.of(stack);
			if (key != null) {
				totals.merge(key, (long) stack.getCount(), Long::sum);
			}
		}
		// The seed that goes back into the ground needs no room.
		Map<AEItemKey, Long> toStore = new LinkedHashMap<>(totals);
		toStore.computeIfPresent(replantSeed, (seed, amount) -> amount > 1 ? amount - 1 : null);
		double insertEnergy = 0.0;
		for (var entry : toStore.entrySet()) {
			insertEnergy += insertCost(entry.getKey(), entry.getValue());
		}
		double extractEnergy = 0.0;
		if (replantSeed != null && totals.getOrDefault(replantSeed, 0L) == 0
				&& grid.getStorageService().getInventory()
						.extract(replantSeed, 1, Actionable.SIMULATE, source) >= 1) {
			extractEnergy = insertCost(replantSeed, 1);
		}
		if (!GridEnergy.has(grid.getEnergyService(), energy + insertEnergy + extractEnergy)) {
			return Result.NO_POWER;
		}
		for (var entry : toStore.entrySet()) {
			if (!fits(entry.getKey(), entry.getValue())) {
				return Result.NO_ROOM;
			}
		}
		Set<ItemEntity> before = itemsAround(pos);
		if (pickFirst && click(pos, state)) {
			GridEnergy.spend(grid.getEnergyService(), energy);
			storeDropped(pos, before);
			return Result.TAKEN;
		}
		if (pickFirst && totals.isEmpty()) {
			return Result.REFUSED;
		}
		if (!level.destroyBlock(pos, false)) {
			return Result.REFUSED;
		}
		GridEnergy.spend(grid.getEnergyService(), energy);
		// What hung on the block, such as cocoa on a jungle log, broke with it.
		storeDropped(pos, before);
		if (again != null) {
			plant(pos, again, totals);
		}
		for (var entry : totals.entrySet()) {
			store(pos, entry.getKey(), entry.getValue());
		}
		return Result.TAKEN;
	}

	/** Into the network; what does not fit drops where the plant is. */
	private void store(BlockPos pos, AEItemKey key, long amount) {
		long remainder = amount - insert(key, amount);
		while (remainder > 0) {
			int batch = (int) Math.min(remainder, key.getMaxStackSize());
			Block.popResource(level, pos, key.toStack(batch));
			remainder -= batch;
		}
	}

	private Set<ItemEntity> itemsAround(BlockPos pos) {
		return new HashSet<>(level.getEntitiesOfClass(ItemEntity.class, new AABB(pos).inflate(1)));
	}

	/** Stores the items that dropped around the block since {@code before}; what does not fit stays there. */
	private void storeDropped(BlockPos pos, Set<ItemEntity> before) {
		for (ItemEntity entity : itemsAround(pos)) {
			ItemStack stack = entity.getItem();
			AEItemKey key = before.contains(entity) || stack.isEmpty() ? null : AEItemKey.of(stack);
			if (key == null) {
				continue;
			}
			long stored = insert(key, stack.getCount());
			if (stored >= stack.getCount()) {
				entity.discard();
			} else if (stored > 0) {
				entity.setItem(stack.copyWithCount(stack.getCount() - (int) stored));
			}
		}
	}

	/** Takes everything the fake player carries. */
	private List<ItemStack> emptyInventory() {
		var inventory = player.getInventory();
		List<ItemStack> taken = new ArrayList<>();
		for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
			ItemStack stack = inventory.removeItemNoUpdate(slot);
			if (!stack.isEmpty()) {
				taken.add(stack);
			}
		}
		return taken;
	}

	/** Puts the young plant back if it can live there and a seed for it is to be had. */
	private void plant(BlockPos pos, Replanting again, Map<AEItemKey, Long> drops) {
		BlockState now = level.getBlockState(pos);
		// A plant that stood in water leaves the water behind.
		if (!now.isAir() && !(now.getBlock() instanceof LiquidBlock) || !again.planted().canSurvive(level, pos)) {
			return;
		}
		AEItemKey seed = AEItemKey.of(again.seed());
		if (drops.getOrDefault(seed, 0L) > 0) {
			drops.merge(seed, -1L, Long::sum);
		} else if (StorageHelper.poweredExtraction(grid.getEnergyService(), grid.getStorageService().getInventory(),
				seed, 1, source) < 1) {
			return;
		}
		if (!level.setBlockAndUpdate(pos, again.planted())) {
			drops.merge(seed, 1L, Long::sum);
		}
	}

	/** Right clicks a bush or vine and stores what it drops. The plant stays. */
	Result pick(BlockPos pos) {
		if (!isSafeToMutate(level, pos)) {
			return Result.REFUSED;
		}
		BlockState state = level.getBlockState(pos);
		if (!allowed(pos, state)) {
			return Result.REFUSED;
		}
		ItemStack fruit = state.getBlock().getCloneItemStack(level, pos, state);
		AEItemKey fruitKey = fruit.isEmpty() ? null : AEItemKey.of(fruit);
		int expectedCount = state.getBlock() instanceof SweetBerryBushBlock ? 3 : 1;
		double insertEnergy = fruitKey == null ? 0.0 : insertCost(fruitKey, expectedCount);
		if (!GridEnergy.has(grid.getEnergyService(), energy + insertEnergy)) {
			return Result.NO_POWER;
		}
		if (fruitKey != null && !fits(fruitKey, expectedCount)) {
			return Result.NO_ROOM;
		}
		Set<ItemEntity> before = itemsAround(pos);
		if (!click(pos, state)) {
			return Result.REFUSED;
		}
		GridEnergy.spend(grid.getEnergyService(), energy);
		storeDropped(pos, before);
		return Result.TAKEN;
	}

	/** Right clicks a plant with an empty hand, as a player does, and tells whether that changed it. */
	private boolean click(BlockPos pos, BlockState state) {
		List<ItemStack> carried = emptyInventory();
		var hit = new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false);
		// Some mods pick here and some in the next call, which the game makes only when asked to.
		var result = state.useItemOn(ItemStack.EMPTY, level, player, InteractionHand.MAIN_HAND, hit);
		if (result == ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION) {
			state.useWithoutItem(level, player, hit);
		}
		// Some mods hand the fruit to whoever picks it. The fake player must not keep it.
		List<ItemStack> handed = emptyInventory();
		carried.forEach(player.getInventory()::add);
		handed.forEach(stack -> store(pos, AEItemKey.of(stack), stack.getCount()));
		return level.getBlockState(pos) != state;
	}

	/** Takes as much of an item on the ground as the network has room for, at the price of a block. */
	void pickUp(ItemEntity drop) {
		ItemStack stack = drop.getItem();
		AEItemKey key = AEItemKey.of(stack);
		if (key == null || !GridEnergy.has(grid.getEnergyService(), energy + insertCost(key, stack.getCount()))) {
			return;
		}
		int taken = (int) insert(key, stack.getCount());
		if (taken == 0) {
			return;
		}
		GridEnergy.spend(grid.getEnergyService(), energy);
		if (taken == stack.getCount()) {
			drop.discard();
		} else {
			drop.setItem(stack.copyWithCount(stack.getCount() - taken));
		}
	}

	/**
	 * Breaking or right clicking a block runs neighbor updates on all four horizontal neighbours;
	 * skipping blocks on the rim of an unloaded chunk avoids synchronously loading that chunk.
	 */
	static boolean isSafeToMutate(ServerLevel level, BlockPos pos) {
		if (!level.isLoaded(pos)) {
			return false;
		}
		for (Direction side : Direction.Plane.HORIZONTAL) {
			if (!level.isLoaded(pos.relative(side))) {
				return false;
			}
		}
		return true;
	}

	private boolean allowed(BlockPos pos, BlockState state) {
		return !state.isAir() && !state.is(FarmingContent.DENIED)
				&& !ItemPickupStrategy.isBlockBlacklisted(state.getBlock())
				&& level.mayInteract(player, pos)
				&& FarmingContent.permission.mayHarvest(level, pos, state, player);
	}

	private static double insertCost(AEItemKey key, long amount) {
		return amount / Math.max(1.0, key.getAmountPerOperation());
	}

	private boolean fits(AEItemKey key, long amount) {
		return grid.getStorageService().getInventory()
				.insert(key, amount, Actionable.SIMULATE, source) >= amount;
	}

	private long insert(AEItemKey key, long amount) {
		if (amount <= 0) {
			return 0;
		}
		return Math.clamp(StorageHelper.poweredInsert(grid.getEnergyService(), grid.getStorageService().getInventory(),
				key, amount, source), 0, amount);
	}
}
