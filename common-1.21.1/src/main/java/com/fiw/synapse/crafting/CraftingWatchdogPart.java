package com.fiw.synapse.crafting;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.core.HolderLookup;
import org.jetbrains.annotations.Nullable;

import com.fiw.synapse.admin.FeatureToggleManager;
import com.fiw.synapse.core.StallTracker;
import com.fiw.synapse.crafting.cpu.CraftingCpus;
import com.fiw.synapse.machine.SignalPart;

import net.minecraft.core.component.DataComponentMap;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.MenuType;

import appeng.api.networking.IGrid;
import appeng.api.networking.IGridNode;
import appeng.api.networking.IGridNodeListener;
import appeng.api.networking.crafting.ICraftingCPU;
import appeng.api.networking.ticking.TickRateModulation;
import appeng.api.networking.ticking.TickingRequest;
import appeng.api.parts.IPartCollisionHelper;
import appeng.api.parts.IPartItem;
import appeng.api.stacks.AEKey;
import appeng.api.stacks.GenericStack;
import appeng.util.SettingsFrom;

/**
 * Cable part that sends a full redstone signal while a crafting job has made no progress and
 * waited for the same things for a set time. It checks once a second on the server and keeps
 * a report of the longest-waiting job for its screen. An optional filter watches only jobs
 * that make one item. Like AE2's level emitter it needs no channel.
 */
public class CraftingWatchdogPart extends SignalPart {
	static final int CHECK_TICKS = 20;

	private final StallTracker<ICraftingCPU, AEKey> tracker = new StallTracker<>();
	private int seconds = StallTracker.DEFAULT_SECONDS;
	private WatchdogReport report = WatchdogReport.IDLE;

	public CraftingWatchdogPart(IPartItem<?> partItem) {
		super(partItem);
	}

	@Override
	protected void onFilterChanged() {
		resetTracker();
	}

	@Override
	protected MenuType<?> menu() {
		return WatchdogContent.menu.get();
	}

	@Nullable
	public AEKey filter() {
		return filterKey();
	}

	public int seconds() {
		return seconds;
	}

	public void setSeconds(long value) {
		seconds = StallTracker.clampSeconds(value);
		getHost().markForSave();
		if (!isClientSide() && report.job() != null) {
			boolean stuck = StallTracker.isStuck(report.ticks(), seconds);
			report = new WatchdogReport(report.running(), report.job(), report.waitingFor(), report.ticks(), stuck);
			setSignal(stuck ? MAX_SIGNAL : 0);
		}
	}

	public WatchdogReport report() {
		return report;
	}

	/** True while the signal is on. */
	public boolean isStuck() {
		return signal() > 0;
	}

	@Override
	public TickingRequest getTickingRequest(IGridNode node) {
		return new TickingRequest(CHECK_TICKS, CHECK_TICKS, false);
	}

	@Override
	public TickRateModulation tickingRequest(IGridNode node, int ticksSinceLastCall) {
		IGrid grid = node.getGrid();
		if (grid == null || !getMainNode().isActive()
				|| !FeatureToggleManager.isItemEnabled(getPartItem().asItem())) {
			resetTracker();
			return TickRateModulation.SAME;
		}
		AEKey filter = filter();
		var now = CraftingCpus.jobs(grid, status -> filter == null || filter.equals(status.crafting().what()));
		if (now.isEmpty()) {
			resetTracker();
			return TickRateModulation.SAME;
		}
		tracker.update(now, ticksSinceLastCall);
		report = tracker.longest()
				.map(stall -> new WatchdogReport(tracker.running(), making(stall.job()),
						CraftingCpus.firstOf(stall.waitingFor()).orElse(null), stall.ticks(),
						StallTracker.isStuck(stall.ticks(), seconds)))
				.orElseGet(() -> new WatchdogReport(tracker.running(), null, null, 0, false));
		setSignal(report.stuck() ? MAX_SIGNAL : 0);
		return TickRateModulation.SAME;
	}

	private void resetTracker() {
		tracker.clear();
		report = WatchdogReport.IDLE;
		setSignal(0);
	}

	@Override
	protected void onMainNodeStateChanged(IGridNodeListener.State reason) {
		super.onMainNodeStateChanged(reason);
		if (!getMainNode().isActive()) {
			resetTracker();
		}
	}

	@Nullable
	private static GenericStack making(ICraftingCPU cpu) {
		var status = cpu.getJobStatus();
		return status == null ? null : status.crafting();
	}

	@Override
	public void readFromNBT(CompoundTag input, HolderLookup.Provider registries) {
		super.readFromNBT(input, registries);
		seconds = StallTracker.clampSeconds((input.contains("seconds") ? input.getInt("seconds") : StallTracker.DEFAULT_SECONDS));
		loadSignal(input.getBoolean("lit") ? MAX_SIGNAL : 0);
	}

	@Override
	public void writeToNBT(CompoundTag output, HolderLookup.Provider registries) {
		super.writeToNBT(output, registries);
		output.putInt("seconds", seconds);
		output.putBoolean("lit", isStuck());
	}

	@Override
	public void exportSettings(SettingsFrom mode, DataComponentMap.Builder builder) {
		super.exportSettings(mode, builder);
		if (mode == SettingsFrom.MEMORY_CARD) {
			builder.set(WatchdogContent.exportedSeconds.get(), seconds);
		}
	}

	@Override
	public void importSettings(SettingsFrom mode, DataComponentMap input, @Nullable Player player) {
		super.importSettings(mode, input, player);
		Integer saved = input.get(WatchdogContent.exportedSeconds.get());
		if (saved != null) {
			setSeconds(saved);
		}
	}

	@Override
	public void getBoxes(IPartCollisionHelper bch) {
		// The boxes of the part model, whose z counts from the other side.
		bch.addBox(4, 4, 13, 12, 12, 14);
		bch.addBox(6, 6, 12, 10, 10, 15);
		bch.addBox(7, 7, 11, 9, 9, 12);
	}
}
