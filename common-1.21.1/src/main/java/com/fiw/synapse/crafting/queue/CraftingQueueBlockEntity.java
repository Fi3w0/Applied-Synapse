package com.fiw.synapse.crafting.queue;

import com.fiw.synapse.SavedTags;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.core.HolderLookup;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;

import org.jetbrains.annotations.Nullable;

import com.fiw.synapse.admin.FeatureToggleManager;
import com.fiw.synapse.core.admin.FeatureId;
import com.fiw.synapse.core.queue.CraftingQueueRules;
import com.fiw.synapse.grid.Ticking;
import com.fiw.synapse.machine.NetworkBlockEntity;
import com.mojang.serialization.Codec;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.level.block.state.BlockState;

import appeng.api.networking.GridFlags;
import appeng.api.networking.IGrid;
import appeng.api.networking.IGridNode;
import appeng.api.networking.ticking.IGridTickable;
import appeng.api.networking.ticking.TickRateModulation;
import appeng.api.networking.ticking.TickingRequest;
import appeng.api.stacks.AEKey;
import appeng.api.stacks.GenericStack;
import appeng.api.storage.AEKeyFilter;

/** ME Crafting Queue block entity: persists waiting jobs and delegates dispatch to {@link QueueDispatcher}. */
public final class CraftingQueueBlockEntity extends NetworkBlockEntity implements IGridTickable, MenuProvider {

	/** Time a loaded queue leaves the rest of its network to load before it judges a saved job. */
	private static final int SETTLE_TICKS = 100;
	private static final Codec<List<QueuedCraft>> QUEUE_CODEC = QueuedCraft.CODEC.listOf();

	private final List<QueuedCraft> queue = new ArrayList<>();
	private final QueueDispatcher dispatcher = new QueueDispatcher(this);
	private long nextId = 1L;
	private Component lastStatus = Component.empty();
	private boolean lastError;
	private int settle;
	private Set<AEKey> sortedFrom = Set.of();
	private List<AEKey> sorted = List.of();

	public CraftingQueueBlockEntity(BlockPos pos, BlockState state) {
		super(CraftingQueueContent.blockEntity.get(), pos, state, 2);
		node().setFlags(GridFlags.REQUIRE_CHANNEL).addService(IGridTickable.class, this);
	}

	public List<QueuedCraft> queue() {
		return List.copyOf(queue);
	}

	public Component lastStatus() {
		return lastStatus;
	}

	public boolean lastError() {
		return lastError;
	}

	/** The craftable keys on the network, sorted by name and capped at {@link CraftingQueueRules#MAX_LISTED}. */
	public List<AEKey> craftables() {
		IGrid grid = activeGrid();
		if (grid == null) {
			return List.of();
		}
		Set<AEKey> found = grid.getCraftingService().getCraftables(AEKeyFilter.none());
		// Viewers ask twice a second; sorting by name again is only worth it when the list changed.
		if (!found.equals(sortedFrom)) {
			sortedFrom = Set.copyOf(found);
			sorted = found.stream()
					.sorted(Comparator.comparing(k -> k.getDisplayName().getString().toLowerCase(Locale.ROOT)))
					.limit(CraftingQueueRules.MAX_LISTED)
					.toList();
		}
		return sorted;
	}

	/** What the CPUs that take network jobs are doing now; all zero while offline. */
	public CpuLoad cpus() {
		IGrid grid = activeGrid();
		return grid == null ? CpuLoad.NONE : CpuLoad.of(grid.getCraftingService());
	}

	/** Enqueues a job that no player asked for. */
	public boolean enqueue(AEKey key, long rawAmount) {
		return enqueue(key, rawAmount, null);
	}

	/** Enqueues a crafting job if the network is online, the key is craftable, and the queue has room. */
	public boolean enqueue(AEKey key, long rawAmount, @Nullable Player player) {
		IGrid grid = activeGrid();
		if (key == null || grid == null) {
			recordStatus(QueueStatus.of("offline"), true);
			return false;
		}
		int maxSize = CraftingQueueRules.clampMaxQueue(CraftingQueueContent.settings.get().maxQueueSize());
		if (queue.size() >= maxSize) {
			recordStatus(QueueStatus.of("full", maxSize), true);
			return false;
		}
		if (!grid.getCraftingService().isCraftable(key)) {
			recordStatus(QueueStatus.of("no_pattern", key.getDisplayName()), true);
			return false;
		}
		if (!CraftingQueueRules.validAmount(rawAmount, key.getAmountPerUnit())) {
			recordStatus(QueueStatus.of("bad_amount", CraftingQueueRules.MAX_AMOUNT), true);
			return false;
		}
		QueuedCraft job = new QueuedCraft(nextId++, new GenericStack(key, rawAmount), 0L,
				Optional.ofNullable(player).map(Player::getUUID));
		queue.add(job);
		recordStatus(QueueStatus.job("queued", job), false);
		setChanged();
		wake();
		return true;
	}

	public boolean cancel(long id) {
		int idx = QueuedCraft.indexOf(queue, id);
		if (idx < 0) {
			return false;
		}
		dispatcher.cancelIfMatching(id);
		QueuedCraft removed = queue.remove(idx);
		recordStatus(QueueStatus.job("cancelled", removed), false);
		setChanged();
		wake();
		return true;
	}

	public boolean move(long id, int delta) {
		int idx = QueuedCraft.indexOf(queue, id);
		if (idx < 0) {
			return false;
		}
		int next = CraftingQueueRules.move(queue, idx, delta);
		if (next != idx) {
			setChanged();
			return true;
		}
		return false;
	}

	public void clearQueue() {
		dispatcher.cancelPending();
		if (!queue.isEmpty()) {
			queue.clear();
			recordStatus(QueueStatus.of("cleared"), false);
			setChanged();
		}
	}

	@Override
	public TickingRequest getTickingRequest(IGridNode gridNode) {
		int interval = Math.max(1, CraftingQueueContent.settings.get().checkIntervalTicks());
		return new TickingRequest(1, interval, queue.isEmpty() && !dispatcher.hasPending());
	}

	@Override
	public TickRateModulation tickingRequest(IGridNode gridNode, int ticksSinceLastCall) {
		IGrid grid = gridNode.getGrid();
		if (level == null || level.isClientSide() || grid == null || !gridNode.isActive()) {
			return TickRateModulation.SLEEP;
		}
		if (!FeatureToggleManager.isEnabled(FeatureId.ME_CRAFTING_QUEUE)) {
			return TickRateModulation.SLEEP;
		}
		if (workingGrid() == null) {
			// A job started now would still be in the queue when the chunk loads, and be made again.
			return TickRateModulation.SLOWER;
		}
		if (settle > 0) {
			// Drives in chunks that load later would look like missing ingredients and drop the job.
			settle -= Math.max(1, ticksSinceLastCall);
			return TickRateModulation.SLOWER;
		}
		return dispatcher.step(level, grid, queue);
	}

	/** Saved with the queue: a job that fails while nobody is near leaves nothing but this line. */
	void recordStatus(Component message, boolean error) {
		if (error != lastError || !message.equals(lastStatus)) {
			lastStatus = message;
			lastError = error;
			setChanged();
		}
	}

	private void wake() {
		Ticking.wake(node());
	}

	@Override
	protected void onNodeCreated() {
		FeatureToggleManager.onToggleChange(this, this::wakeIfWaiting);
	}

	private void wakeIfWaiting() {
		if (!isRemoved() && !queue.isEmpty() && FeatureToggleManager.isEnabled(FeatureId.ME_CRAFTING_QUEUE)) {
			wake();
		}
	}

	@Override
	protected void onNodeStateChanged() {
		super.onNodeStateChanged();
		if (!queue.isEmpty()) {
			wake();
		}
	}

	@Override
	public void setRemoved() {
		FeatureToggleManager.removeToggleListener(this);
		super.setRemoved();
		dispatcher.cancelPending();
	}

	@Override
	public void onChunkUnloaded() {
		FeatureToggleManager.removeToggleListener(this);
		super.onChunkUnloaded();
		dispatcher.cancelPending();
	}

	@Override
	protected void loadAdditional(CompoundTag input, HolderLookup.Provider registries) {
		super.loadAdditional(input, registries);
		queue.clear();
		restore(SavedTags.read(input, registries, "queue", QUEUE_CODEC).orElse(List.of()), (input.contains("nextId") ? input.getLong("nextId") : 1L));
		lastStatus = SavedTags.read(input, registries, "status", ComponentSerialization.CODEC).orElse(Component.empty());
		lastError = !lastStatus.equals(Component.empty()) && input.getBoolean("failed");
		settle = queue.isEmpty() ? 0 : SETTLE_TICKS;
	}

	/**
	 * Takes saved jobs over. A job without an amount is dropped, as AE2 cannot plan it. Ids that
	 * are not positive, repeat or leave no room for a next one would make jobs that cannot be
	 * cancelled, so then all jobs are numbered again.
	 */
	private void restore(List<QueuedCraft> saved, long savedNextId) {
		saved.stream().filter(job -> job.amount() > 0).forEach(queue::add);
		long highest = queue.stream().mapToLong(QueuedCraft::id).max().orElse(0);
		boolean sound = highest < Long.MAX_VALUE && savedNextId < Long.MAX_VALUE
				&& queue.stream().allMatch(job -> job.id() > 0)
				&& queue.stream().mapToLong(QueuedCraft::id).distinct().count() == queue.size();
		if (!sound) {
			for (int i = 0; i < queue.size(); i++) {
				queue.set(i, queue.get(i).withId(i + 1L));
			}
			highest = queue.size();
			savedNextId = 1;
		}
		nextId = Math.max(1, Math.max(savedNextId, highest + 1));
	}

	@Override
	protected void saveAdditional(CompoundTag output, HolderLookup.Provider registries) {
		super.saveAdditional(output, registries);
		SavedTags.write(output, registries, "queue", QUEUE_CODEC, queue);
		output.putLong("nextId", nextId);
		SavedTags.write(output, registries, "status", ComponentSerialization.CODEC, lastStatus);
		output.putBoolean("failed", lastError);
	}

	@Override
	public AbstractContainerMenu createMenu(int containerId, Inventory inventory, Player player) {
		return new CraftingQueueMenu(containerId, inventory, this);
	}
}
