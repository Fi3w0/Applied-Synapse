package com.fiw.synapse.bus;

import appeng.menu.locator.MenuLocators;
import appeng.menu.MenuOpener;
import appeng.menu.ISubMenu;
import net.minecraft.nbt.CompoundTag;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.jetbrains.annotations.Nullable;

import com.fiw.synapse.admin.FeatureToggleManager;
import com.fiw.synapse.core.Saturated;
import com.fiw.synapse.filter.KeyRuleFilter;
import com.fiw.synapse.grid.Ticking;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;

import appeng.api.networking.IGrid;
import appeng.api.networking.energy.IEnergySource;
import appeng.api.parts.IPartItem;
import appeng.api.stacks.AEKey;
import appeng.api.stacks.AEKeyType;
import appeng.api.storage.MEStorage;
import appeng.core.definitions.AEItems;
import appeng.core.settings.TickRates;
import appeng.parts.automation.IOBusPart;
import appeng.parts.automation.StackWorldBehaviors;
import appeng.util.Platform;
import appeng.util.SettingsFrom;

/**
 * Shared base of the Rule Import and Export Buses. It keeps AE2's ticking, sleeping, redstone
 * modes and upgrade slots from {@link IOBusPart} and replaces the slot filter with
 * the installed Rule Filter. AE2's 63 config slots exist but are never shown or read.
 */
public abstract class RuleIOBusPart extends IOBusPart implements RuleBusHost, PriorityBoundHost {
	private final BusCards cards = new BusCards();
	private final ExternalTarget target = new ExternalTarget();
	private final HeldBack heldBack = new HeldBack();
	private boolean boundEnabled;
	private int bound;
	private AEKey lastMovedKey;
	private long lastMovedAmount;
	private boolean targetPresent;

	protected RuleIOBusPart(TickRates tickRates, IPartItem<?> partItem) {
		super(tickRates, StackWorldBehaviors.hasExportStrategyFilter(), partItem);
		getMainNode().setIdlePowerUsage(2);
	}

	@Override
	public ItemStack getMainMenuIcon() {
		return new ItemStack(getPartItem());
	}

	@Override
	public void returnToMainMenu(Player player, ISubMenu subMenu) {
		MenuOpener.returnTo(getMenuType(), player, MenuLocators.forPart(this));
	}

	/**
	 * Delivers anything held back from an earlier move first; new moves wait until it is all
	 * in the network.
	 */
	@Override
	protected final boolean doBusWork(IGrid grid) {
		if (!FeatureToggleManager.isItemEnabled(getPartItem().asItem())) {
			return false;
		}
		if (!heldBack.isEmpty()) {
			boolean moved = deliverHeldBack(grid);
			if (moved) {
				getHost().markForSave();
			}
			return moved;
		}
		return moveStacks(grid);
	}

	private boolean deliverHeldBack(IGrid grid) {
		IEnergySource energy = grid.getEnergyService();
		boolean moved = heldBack.deliverPowered(networkSide(grid), energy, source, this::stillAttached,
				this::keepBack);
		if (!boundIsMinimum() && !heldBack.isEmpty()) {
			moved |= heldBack.deliver(grid.getStorageService().getInventory(), source, this::stillAttached,
					this::keepBack);
		}
		return moved;
	}

	/** One bus operation; true when something moved. */
	protected abstract boolean moveStacks(IGrid grid);

	/** True while the bus holds items it took but could not deliver yet (the scanner reports it as stuck). */
	public boolean isHoldingBack() {
		return !heldBack.isEmpty();
	}

	/** First key held back (for tooltips), or null. */
	public AEKey heldBackKey() {
		return heldBack.firstKey();
	}

	/** Total held-back amount for the first held-back key (0 if none). */
	public long heldBackAmount() {
		return heldBack.firstAmount();
	}

	@Override
	public AEKey lastMovedKey() {
		return lastMovedKey;
	}

	@Override
	public long lastMovedAmount() {
		return lastMovedAmount;
	}

	/** True when the last operation saw a target inventory on the faced side. */
	public boolean hasTarget() {
		return targetPresent;
	}

	/** True when the bus is online but paused by its Redstone Card setting. */
	public boolean isRedstoneBlocked() {
		return getMainNode().isActive() && super.isSleeping();
	}

	@Override
	protected boolean isSleeping() {
		return super.isSleeping() || (!hasHeldBack() && !cards.hasInstalledFilter(getUpgrades()));
	}

	protected void recordMove(AEKey key, long amount) {
		if (key != null && amount > 0) {
			lastMovedKey = key;
			lastMovedAmount = amount;
		}
	}

	/** Keeps what a move could neither deliver nor put back, or drops it if the bus was just removed. */
	public void holdBack(AEKey key, long amount) {
		if (amount <= 0) {
			return;
		}
		keepBack(key, amount);
		if (stillAttached()) {
			getHost().markForSave();
			Ticking.wake(getMainNode());
		}
	}

	private void keepBack(AEKey key, long amount) {
		if (!stillAttached()) {
			Level level = getLevel();
			if (level != null && !level.isClientSide() && getBlockEntity() != null) {
				List<ItemStack> drops = new ArrayList<>();
				key.addDrops(amount, drops, level, getBlockEntity().getBlockPos());
				Platform.spawnDrops(level, getBlockEntity().getBlockPos(), drops);
			}
			return;
		}
		heldBack.add(key, amount);
	}

	protected boolean stillAttached() {
		return getHost() != null && getHost().getPart(getSide()) == this
				&& getBlockEntity() != null && !getBlockEntity().isRemoved();
	}

	protected boolean hasHeldBack() {
		return !heldBack.isEmpty();
	}

	@Override
	public void addAdditionalDrops(List<ItemStack> drops, boolean wrenched) {
		super.addAdditionalDrops(drops, wrenched);
		heldBack.addDrops(drops, getLevel(), getBlockEntity().getBlockPos());
	}

	@Override
	public void clearContent() {
		super.clearContent();
		heldBack.clear();
	}

	@Override
	public KeyRuleFilter installedFilter() {
		return cards.filter(getUpgrades());
	}

	@Override
	public long regulatorLimit() {
		return cards.regulator(getUpgrades());
	}

	/** The regulator's N in a key's amount units (a fluid's N counts buckets), or -1. */
	protected long regulatorAmount(AEKey key) {
		long limit = regulatorLimit();
		return limit < 0 ? -1 : scaleByUnit(limit, key);
	}

	/** Saturating multiply of a non-negative regulator limit by a key's unit size. */
	static long scaleByUnit(long limit, AEKey key) {
		return Saturated.times(limit, Math.max(1, key.getAmountPerUnit()));
	}

	/** AE2's Speed Card steps times the server's multiplier. */
	@Override
	protected int getOperationsPerTick() {
		return BusContent.settings.get().operations(getInstalledUpgrades(AEItems.SPEED_CARD));
	}

	/** The faced inventory, one storage per key type; empty when there is none. */
	protected Map<AEKeyType, MEStorage> openTarget(boolean extractableOnly) {
		Map<AEKeyType, MEStorage> found = target.open((ServerLevel) getLevel(), getBlockEntity().getBlockPos(),
				getSide(), extractableOnly);
		targetPresent = !found.isEmpty();
		return found;
	}

	@Override
	public void upgradesChanged() {
		cards.changed();
		super.upgradesChanged();
	}

	/**
	 * The network storage this bus may use: all of it, or with the bound on only the priorities
	 * inside it. With bounds turned off at startup the setting is ignored.
	 */
	protected MEStorage networkSide(IGrid grid) {
		MEStorage network = grid.getStorageService().getInventory();
		return boundEnabled ? PriorityBounds.bounded(network, bound, boundIsMinimum()) : network;
	}

	@Override
	public boolean boundEnabled() {
		return boundEnabled;
	}

	@Override
	public void setBoundEnabled(boolean enabled) {
		boundEnabled = enabled;
		getHost().markForSave();
	}

	/** The bound itself, set from AE2's priority screen. */
	@Override
	public int getPriority() {
		return bound;
	}

	@Override
	public void setPriority(int newValue) {
		bound = newValue;
		getHost().markForSave();
	}

	@Override
	public void readFromNBT(CompoundTag extra) {
		super.readFromNBT(extra);
		boundEnabled = extra.getBoolean("bound_enabled");
		bound = extra.getInt("priority_bound");
		heldBack.read(extra);
		cards.changed();
	}

	@Override
	public void writeToNBT(CompoundTag extra) {
		super.writeToNBT(extra);
		extra.putBoolean("bound_enabled", boundEnabled);
		extra.putInt("priority_bound", bound);
		heldBack.write(extra);
	}

	@Override
	public void exportSettings(SettingsFrom mode, CompoundTag output) {
		super.exportSettings(mode, output);
		if (mode == SettingsFrom.MEMORY_CARD) {
			BusContent.exportedBound.writeTo(output, boundEnabled);
		}
	}

	@Override
	public void importSettings(SettingsFrom mode, CompoundTag input, @Nullable Player player) {
		super.importSettings(mode, input, player);
		Boolean bounded = BusContent.exportedBound.readFrom(input);
		if (bounded != null) {
			setBoundEnabled(bounded);
		}
	}

	@Override
	public void onNeighborChanged(BlockGetter level, BlockPos pos, BlockPos neighbor) {
		super.onNeighborChanged(level, pos, neighbor);
		if (pos.relative(getSide()).equals(neighbor)) {
			target.reset();
		}
	}

	@Override
	protected MenuType<?> getMenuType() {
		return BusContent.menu.get();
	}
}
