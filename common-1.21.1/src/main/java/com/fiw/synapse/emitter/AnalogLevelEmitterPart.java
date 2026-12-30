package com.fiw.synapse.emitter;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.core.HolderLookup;
import org.jetbrains.annotations.Nullable;

import com.fiw.synapse.admin.FeatureToggleManager;
import com.fiw.synapse.core.AnalogSignal;
import com.fiw.synapse.core.Saturated;
import com.fiw.synapse.machine.SignalPart;

import net.minecraft.core.component.DataComponentMap;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.MenuType;

import appeng.api.networking.IGridNode;
import appeng.api.networking.IGridNodeListener;
import appeng.api.networking.IStackWatcher;
import appeng.api.networking.storage.IStorageWatcherNode;
import appeng.api.networking.ticking.TickRateModulation;
import appeng.api.networking.ticking.TickingRequest;
import appeng.api.parts.IPartCollisionHelper;
import appeng.api.parts.IPartItem;
import appeng.api.stacks.AEKey;
import appeng.util.SettingsFrom;

/**
 * Cable part that gives a redstone strength from 0 to 15 for the stock of one item or fluid
 * between a lower and an upper bound. Like AE2's level emitter it needs no channel. All
 * values are worked out on the server; the client only learns the strength for the model.
 * A slow tick re-checks the admin toggle, so switching it off turns the signal off.
 */
public class AnalogLevelEmitterPart extends SignalPart implements BoundedEmitter {
	/** How often the admin toggle is re-checked. */
	private static final int TOGGLE_CHECK_TICKS = 20;
	private long lower = AnalogSignal.DEFAULT_LOWER;
	private long upper = AnalogSignal.DEFAULT_UPPER;
	private long stock;
	private long ticks;
	@Nullable
	private IStackWatcher watcher;

	/** Number of server tick requests run by this emitter (for tests and diagnostics). */
	public long tickCount() {
		return ticks;
	}

	public AnalogLevelEmitterPart(IPartItem<?> partItem) {
		super(partItem);
		getMainNode().addService(IStorageWatcherNode.class, new IStorageWatcherNode() {
			@Override
			public void updateWatcher(IStackWatcher newWatcher) {
				watcher = newWatcher;
				configureWatcher();
			}

			@Override
			public void onStackChange(AEKey what, long amount) {
				if (what.equals(watchedKey())) {
					stock = Saturated.wrapped(amount);
					updateSignal();
				}
			}
		});
	}

	@Override
	protected void onFilterChanged() {
		configureWatcher();
	}

	@Override
	protected MenuType<?> menu() {
		return EmitterContent.menu.get();
	}

	@Override
	public void addToWorld() {
		super.addToWorld();
		if (!isClientSide()) {
			FeatureToggleManager.onToggleChange(this, this::updateSignal);
		}
	}

	@Override
	public void removeFromWorld() {
		FeatureToggleManager.removeToggleListener(this);
		super.removeFromWorld();
	}

	@Override
	public TickingRequest getTickingRequest(IGridNode node) {
		return new TickingRequest(TOGGLE_CHECK_TICKS, TOGGLE_CHECK_TICKS, true);
	}

	@Override
	public TickRateModulation tickingRequest(IGridNode node, int ticksSinceLastCall) {
		ticks++;
		updateSignal();
		return TickRateModulation.SLEEP;
	}

	@Override
	@Nullable
	public AEKey watchedKey() {
		return filterKey();
	}

	@Override
	public long lower() {
		return lower;
	}

	@Override
	public long upper() {
		return upper;
	}

	public long stock() {
		return stock;
	}

	@Override
	public void setBounds(long lower, long upper) {
		this.lower = Math.max(0, lower);
		this.upper = Math.max(0, upper);
		getHost().markForSave();
		updateSignal();
	}

	/** The redstone strength sent out now: 0 without power or without an item to watch. */
	public int strength() {
		return signal();
	}

	/** True when the model should show the lit emitter. */
	protected boolean isLit() {
		return strength() > 0;
	}

	private void configureWatcher() {
		if (watcher != null) {
			watcher.reset();
			AEKey key = watchedKey();
			if (key != null) {
				watcher.add(key);
			}
		}
		var grid = getMainNode().getGrid();
		AEKey key = watchedKey();
		stock = grid == null || key == null ? 0
				: Saturated.wrapped(grid.getStorageService().getCachedInventory().get(key));
		updateSignal();
	}

	private void updateSignal() {
		if (isClientSide()) {
			return;
		}
		setSignal(getMainNode().isActive() && watchedKey() != null
				&& FeatureToggleManager.isItemEnabled(getPartItem().asItem())
				? AnalogSignal.strength(stock, lower, upper)
				: 0);
	}

	@Override
	protected void onMainNodeStateChanged(IGridNodeListener.State reason) {
		super.onMainNodeStateChanged(reason);
		if (getMainNode().hasGridBooted()) {
			configureWatcher();
		} else if (!getMainNode().isPowered()) {
			updateSignal();
		}
	}

	@Override
	public void readFromNBT(CompoundTag input, HolderLookup.Provider registries) {
		super.readFromNBT(input, registries);
		lower = Math.max(0, (input.contains("lower") ? input.getLong("lower") : AnalogSignal.DEFAULT_LOWER));
		upper = Math.max(0, (input.contains("upper") ? input.getLong("upper") : AnalogSignal.DEFAULT_UPPER));
		loadSignal(input.getInt("strength"));
	}

	@Override
	public void writeToNBT(CompoundTag output, HolderLookup.Provider registries) {
		super.writeToNBT(output, registries);
		output.putLong("lower", lower);
		output.putLong("upper", upper);
		output.putInt("strength", signal());
	}

	@Override
	public void exportSettings(SettingsFrom mode, DataComponentMap.Builder builder) {
		super.exportSettings(mode, builder);
		if (mode == SettingsFrom.MEMORY_CARD) {
			builder.set(EmitterContent.exportedBounds.get(), new AnalogBounds(lower, upper));
		}
	}

	@Override
	public void importSettings(SettingsFrom mode, DataComponentMap input, @Nullable Player player) {
		super.importSettings(mode, input, player);
		AnalogBounds bounds = input.get(EmitterContent.exportedBounds.get());
		if (bounds != null) {
			setBounds(bounds.lower(), bounds.upper());
		}
	}

	@Override
	public void getBoxes(IPartCollisionHelper bch) {
		// The boxes of the part model, whose z counts from the other side.
		bch.addBox(3, 5, 12, 13, 11, 13);
		bch.addBox(4, 7, 13, 6, 9, 14);
		bch.addBox(7, 7, 11, 9, 9, 15);
		bch.addBox(10, 7, 13, 12, 9, 16);
	}
}
