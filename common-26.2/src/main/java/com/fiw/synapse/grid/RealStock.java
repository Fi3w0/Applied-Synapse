package com.fiw.synapse.grid;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.fiw.synapse.core.Saturated;

import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.entity.BaseContainerBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.ChestType;

import org.jetbrains.annotations.Nullable;

import appeng.api.config.Actionable;
import appeng.api.networking.IGrid;
import appeng.api.networking.IGridNode;
import appeng.api.networking.security.IActionSource;
import appeng.api.parts.IPartHost;
import appeng.api.stacks.AEKey;
import appeng.api.storage.IStorageProvider;
import appeng.api.storage.MEStorage;
import appeng.blockentity.AEBaseBlockEntity;
import appeng.blockentity.storage.DriveBlockEntity;
import appeng.helpers.InterfaceLogicHost;
import appeng.parts.AEBasePart;

/**
 * Tells what a network holds from what it only seems to hold: two storage buses on one chest count it twice.
 * It goes by the blocks the buses face and takes nothing out to try, since not every storage takes back what
 * it gave. Made for one look; blocks and parts may change after it.
 */
public final class RealStock {
	/**
	 * @param place what it shows: the block, or what several blocks share
	 * @param known false for a block of another mod, which may share its contents with others
	 * @param network the network it shows, or null
	 */
	private record View(MEStorage storage, Object place, boolean known, @Nullable IGrid network) {
	}

	/** One count of one key. Each place and each network is counted once, on whatever way it is reached. */
	private static final class Count {
		private final Map<Object, Long> places = new HashMap<>();
		private final Set<Long> doubtful = new HashSet<>();
		private final Set<IGrid> been = new HashSet<>();
		private long shown;
	}

	private final IGrid grid;
	private final IActionSource source;
	private final Map<IGrid, List<View>> networks = new HashMap<>();

	public RealStock(IGrid grid, IActionSource source) {
		this.grid = grid;
		this.source = source;
	}

	/**
	 * The least of a key that must be there, given what the network says it has.
	 *
	 * @param careful for what cannot be undone: blocks nobody knows, that show the same amount, may be one
	 */
	public long least(AEKey key, long seen, boolean careful) {
		Count count = new Count();
		long found = add(grid, key, careful, count);
		// Storage without a place in the world. With other networks nobody can tell it from what they show.
		long rest = count.been.size() > 1 ? 0 : Math.max(0, seen - count.shown);
		return Math.min(seen, Saturated.add(found, rest));
	}

	private long add(IGrid network, AEKey key, boolean careful, Count count) {
		count.been.add(network);
		long sum = 0;
		for (View view : networks.computeIfAbsent(network, this::views)) {
			if (view.network() != null && count.been.contains(view.network())) {
				continue;
			}
			long amount = Saturated.wrapped(view.storage().extract(key, Long.MAX_VALUE, Actionable.SIMULATE, source));
			if (amount <= 0) {
				continue;
			}
			if (view.network() != null) {
				sum = Saturated.add(sum, Math.min(amount, add(view.network(), key, careful, count)));
				continue;
			}
			count.shown = Saturated.add(count.shown, amount);
			Long before = count.places.merge(view.place(), 0L, Math::max);
			if (amount > before) {
				count.places.put(view.place(), amount);
				if (before > 0 || view.known() || !careful || count.doubtful.add(amount)) {
					sum = Saturated.add(sum, amount - before);
				}
			}
		}
		return sum;
	}

	private List<View> views(IGrid network) {
		List<View> views = new ArrayList<>();
		for (IGridNode node : network.getNodes()) {
			IStorageProvider provider = node.getService(IStorageProvider.class);
			if (provider != null) {
				provider.mountInventories((storage, priority) -> {
					View view = view(storage, node.getOwner());
					if (view != null) {
						views.add(view);
					}
				});
			}
		}
		return views;
	}

	@Nullable
	private static View view(MEStorage storage, Object owner) {
		if (owner instanceof AEBasePart part && part.getSide() != null && part.getLevel() != null) {
			return faced(storage, part);
		}
		if (owner instanceof BlockEntity block && block.getLevel() != null && !(owner instanceof DriveBlockEntity)) {
			return new View(storage, place(block.getLevel(), block.getBlockPos()), true, null);
		}
		// Nothing else can show what is in a cell of a drive.
		return new View(storage, storage, true, null);
	}

	/** Null for an interface without a network. */
	@Nullable
	private static View faced(MEStorage storage, AEBasePart part) {
		Level level = part.getLevel();
		BlockPos pos = part.getBlockEntity().getBlockPos().relative(part.getSide());
		if (!level.isLoaded(pos)) {
			return new View(storage, place(level, pos), false, null);
		}
		BlockEntity block = level.getBlockEntity(pos);
		Object device = block instanceof IPartHost host ? host.getPart(part.getSide().getOpposite()) : block;
		if (device instanceof InterfaceLogicHost host && host.getInterfaceLogic().getConfig().isEmpty()) {
			IGridNode node = host.getInterfaceLogic().getActionableNode();
			IGrid other = node == null ? null : node.getGrid();
			return other == null ? null : new View(storage, other, true, other);
		}
		BlockState state = level.getBlockState(pos);
		if (block instanceof BaseContainerBlockEntity && state.hasProperty(ChestBlock.TYPE)
				&& state.getValue(ChestBlock.TYPE) != ChestType.SINGLE) {
			BlockPos half = pos.relative(ChestBlock.getConnectedDirection(state));
			pos = half.compareTo(pos) < 0 ? half : pos;
		}
		boolean known = block == null || block instanceof BaseContainerBlockEntity
				|| block instanceof AEBaseBlockEntity && !(block instanceof IPartHost);
		return new View(storage, place(level, pos), known, null);
	}

	private static GlobalPos place(Level level, BlockPos pos) {
		return GlobalPos.of(level.dimension(), pos.immutable());
	}
}
