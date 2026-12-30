package com.fiw.synapse.bus;

import com.fiw.synapse.PartAppearance;
import appeng.api.parts.IPartModel;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.core.HolderLookup;
import java.util.IdentityHashMap;
import java.util.Map;

import org.jetbrains.annotations.Nullable;

import com.fiw.synapse.admin.FeatureToggleManager;
import com.fiw.synapse.filter.KeyRuleFilter;
import com.fiw.synapse.grid.Ticking;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.phys.Vec3;

import appeng.api.behaviors.ExternalStorageStrategy;
import appeng.api.networking.IGridNode;
import appeng.api.networking.IGridNodeListener;
import appeng.api.networking.ticking.IGridTickable;
import appeng.api.networking.ticking.TickRateModulation;
import appeng.api.networking.ticking.TickingRequest;
import appeng.api.parts.IPartCollisionHelper;
import appeng.api.parts.IPartItem;
import appeng.api.stacks.AEKey;
import appeng.api.stacks.AEKeyType;
import appeng.api.storage.IStorageMounts;
import appeng.api.storage.IStorageProvider;
import appeng.api.storage.MEStorage;
import appeng.api.util.AECableType;
import appeng.core.settings.TickRates;
import appeng.helpers.IPriorityHost;
import appeng.me.storage.CompositeStorage;
import appeng.menu.ISubMenu;
import appeng.menu.MenuOpener;
import appeng.menu.locator.MenuLocators;
import appeng.parts.automation.StackWorldBehaviors;
import appeng.parts.automation.UpgradeablePart;
import appeng.util.Platform;

/**
 * ME Rule Storage Bus: mounts the faced inventory as network storage, limited by the Rule
 * Filter. AE2's StorageBusPart cannot take another filter (its createFilter is private and
 * its upgrade hooks are final), so this is a trimmed copy of it on UpgradeablePart:
 * extractable items only, its own priority. Like AE2's, it links to an ME network the faced
 * block offers (an ME Interface) before it looks for plain inventories.
 */
public final class RuleStorageBusPart extends UpgradeablePart
		implements RuleBusHost, IStorageProvider, IPriorityHost, IGridTickable {
	private static final PartAppearance MODELS = PartAppearance.bus("storage_bus");

	@Override
	public IPartModel getStaticModels() {
		return MODELS.select(isPowered(), isActive());
	}

	private final BusCards cards = new BusCards();
	private final RuleStorageView view = new RuleStorageView(this::activeFilter, this::inventory,
			this::liveStorage, this::description, this::regulatorLimit,
			() -> getLevel().getGameTime(), this::recordMove);
	private final FacedNetwork facedNetwork;
	private final FacedBlock facedBlock = new FacedBlock();
	private Component description;
	private Map<AEKeyType, ExternalStorageStrategy> strategies;
	private Map<AEKeyType, MEStorage> liveStorages = Map.of();
	private MEStorage inventory;
	private boolean needsUpdate = true;
	private boolean wasOnline;
	private int priority;
	private AEKey lastMovedKey;
	private long lastMovedAmount;
	private long targetChecks;

	public long targetCheckCount() { return targetChecks; }

	/** How many times the rules went over the whole list of the inventory (for tests and diagnostics). */
	public long listsBuilt() { return view.listsBuilt(); }

	public RuleStorageBusPart(IPartItem<?> partItem) {
		super(partItem);
		facedNetwork = BusContent.facedNetwork.create(this, this::targetInvalidated);
		getMainNode().setIdlePowerUsage(1)
				.addService(IStorageProvider.class, this)
				.addService(IGridTickable.class, this);
	}

	@Override
	public KeyRuleFilter installedFilter() { return cards.filter(getUpgrades()); }

	/** The filter the mounted storage uses: none while the admin toggle has this bus switched off. */
	private KeyRuleFilter activeFilter() {
		return FeatureToggleManager.isItemEnabled(getPartItem().asItem()) ? installedFilter() : null;
	}

	@Override
	public long regulatorLimit() { return cards.regulator(getUpgrades()); }

	@Override
	public AEKey lastMovedKey() { return lastMovedKey; }

	@Override
	public long lastMovedAmount() { return lastMovedAmount; }

	public boolean hasTarget() { return inventory != null; }

	private void recordMove(AEKey key, long amount) {
		if (key != null && amount > 0) {
			lastMovedKey = key;
			lastMovedAmount = amount;
		}
	}

	private Component description() {
		if (description == null) {
			description = new ItemStack(getPartItem()).getHoverName();
		}
		return description;
	}

	private MEStorage inventory() {
		return getMainNode().isOnline() && targetAlive() && !facesOwnNetwork() ? inventory : null;
	}

	/** An interface of the bus's own network would only list the network inside itself again. */
	private boolean facesOwnNetwork() {
		var grid = getMainNode().getGrid();
		return grid != null && inventory == grid.getStorageService().getInventory();
	}

	private MEStorage liveStorage(AEKeyType type) {
		return getMainNode().isOnline() && targetAlive() ? liveStorages.get(type) : null;
	}

	private boolean targetAlive() {
		targetChecks++;
		return inventory != null && getBlockEntity() != null && !getBlockEntity().isRemoved()
				&& tickingLevel() != null && facedBlock.stands(tickingLevel(), targetPos());
	}

	private BlockPos targetPos() {
		return getBlockEntity().getBlockPos().relative(getSide());
	}

	/** The level while the faced block's chunk ticks, else null. */
	@Nullable
	private ServerLevel tickingLevel() {
		return getLevel() instanceof ServerLevel level && Platform.areBlockEntitiesTicking(level, targetPos())
				? level : null;
	}

	@Override
	public void addToWorld() {
		super.addToWorld();
		facedNetwork.watch();
		if (!isClientSide()) {
			FeatureToggleManager.onToggleChange(this, this::onToggleChanged);
		}
		needsUpdate = true;
	}

	@Override
	public void removeFromWorld() {
		FeatureToggleManager.removeToggleListener(this);
		super.removeFromWorld();
	}

	private void onToggleChanged() {
		if (cards.hasInstalledFilter(getUpgrades())) {
			remount();
		}
	}

	/** The old inventory must not be used any more; the next tick looks for the new one. */
	private void targetInvalidated() {
		inventory = null;
		liveStorages = Map.of();
		needsUpdate = true;
		alert();
	}

	private void alert() {
		Ticking.alert(getMainNode());
	}

	@Override
	protected int getUpgradeSlots() { return 5; }

	@Override
	public void upgradesChanged() {
		cards.changed();
		remount();
		Ticking.wake(getMainNode());
	}

	@Override
	protected void onMainNodeStateChanged(IGridNodeListener.State reason) {
		boolean online = getMainNode().isOnline();
		if (online != wasOnline) {
			wasOnline = online;
			getHost().markForUpdate();
			remount();
		}
	}

	private void remount() {
		IStorageProvider.requestUpdate(getMainNode());
		getMainNode().ifPresent((grid, node) -> grid.getStorageService().invalidateCache());
	}

	@Override
	public void mountInventories(IStorageMounts mounts) {
		if (getMainNode().isOnline() && inventory != null && activeFilter() != null) {
			mounts.mount(view, priority);
		}
	}

	@Override
	public void onNeighborChanged(BlockGetter level, BlockPos pos, BlockPos neighbor) {
		if (!pos.relative(getSide()).equals(neighbor) || isClientSide()) {
			return;
		}
		checkTargetChanged();
	}

	@Override
	public void onUpdateShape(Direction side) {
		if (side == getSide() && !isClientSide()) {
			checkTargetChanged();
		}
	}

	private void checkTargetChanged() {
		if (inventory == null || !(getLevel() instanceof ServerLevel level)
				|| !facedBlock.isUntouched(level, targetPos())) {
			strategies = null;
			needsUpdate = true;
			updateTarget();
		}
		alert();
	}

	@Override
	public TickingRequest getTickingRequest(IGridNode node) {
		return new TickingRequest(TickRates.StorageBus, !cards.hasInstalledFilter(getUpgrades()));
	}

	/** Finds the inventory when asked to, then lets AE2's composite storage watch it for changes. */
	@Override
	public TickRateModulation tickingRequest(IGridNode node, int ticksSinceLastCall) {
		if (!cards.hasInstalledFilter(getUpgrades())) {
			return TickRateModulation.SLEEP;
		}
		ServerLevel level = tickingLevel();
		if (needsUpdate || level == null || !facedBlock.isUntouched(level, targetPos())) {
			updateTarget();
		}
		if (inventory instanceof CompositeStorage external) {
			var rate = external.onTick();
			if (rate == TickRateModulation.URGENT) {
				view.contentsChanged();
			}
			return rate;
		}
		// A network needs no look at its contents, and a block that gets an inventory tells about it.
		return needsUpdate ? TickRateModulation.SLOWER : TickRateModulation.SLEEP;
	}

	private void updateTarget() {
		view.contentsChanged();
		boolean had = inventory != null;
		ServerLevel level = tickingLevel();
		if (level == null) {
			strategies = null;
			needsUpdate = true;
			inventory = null;
			liveStorages = Map.of();
			facedBlock.forget();
			if (had) {
				remount();
			}
			return;
		}
		needsUpdate = false;
		boolean targetChanged = facedBlock.look(level, targetPos());
		MEStorage network = facedNetwork.find();
		if (network != null) {
			liveStorages = Map.of();
			if (network != inventory) {
				inventory = network;
				remount();
			}
			return;
		}
		if (strategies == null || targetChanged) {
			strategies = StackWorldBehaviors.createExternalStorageStrategies(level, targetPos(), getSide().getOpposite());
		}
		Map<AEKeyType, MEStorage> found = new IdentityHashMap<>(2);
		Map<AEKeyType, MEStorage> readable = new IdentityHashMap<>(2);
		for (var entry : strategies.entrySet()) {
			MEStorage wrapper = entry.getValue().createWrapper(true, this::alert);
			if (wrapper != null) {
				found.put(entry.getKey(), wrapper);
				MEStorage all = entry.getValue().createWrapper(false, this::alert);
				readable.put(entry.getKey(), all != null ? all : wrapper);
			}
		}
		if (found.isEmpty()) {
			inventory = null;
			liveStorages = Map.of();
		} else {
			liveStorages = readable;
			if (inventory instanceof CompositeStorage external && !targetChanged) {
				external.setStorages(found);
			} else {
				inventory = new CompositeStorage(found);
			}
		}
		if (had != (inventory != null) || (inventory != null && targetChanged)) {
			remount();
		}
	}

	@Override
	public int getPriority() { return priority; }

	@Override
	public void setPriority(int newValue) {
		priority = newValue;
		getHost().markForSave();
		remount();
	}

	@Override
	public void readFromNBT(CompoundTag input, HolderLookup.Provider registries) {
		super.readFromNBT(input, registries);
		priority = input.getInt("priority");
		cards.changed();
	}

	@Override
	public void writeToNBT(CompoundTag output, HolderLookup.Provider registries) {
		super.writeToNBT(output, registries);
		output.putInt("priority", priority);
	}

	@Override
	public boolean onUseWithoutItem(Player player, Vec3 pos) {
		if (!isClientSide()) {
			MenuOpener.open(BusContent.menu.get(), player, MenuLocators.forPart(this));
		}
		return true;
	}

	@Override
	public void returnToMainMenu(Player player, ISubMenu subMenu) {
		MenuOpener.returnTo(BusContent.menu.get(), player, MenuLocators.forPart(this));
	}

	@Override
	public ItemStack getMainMenuIcon() { return new ItemStack(getPartItem()); }

	@Override
	public void getBoxes(IPartCollisionHelper bch) {
		bch.addBox(3, 3, 15, 13, 13, 16);
		bch.addBox(2, 2, 14, 14, 14, 15);
		bch.addBox(5, 5, 12, 11, 11, 14);
	}

	@Override
	public float getCableConnectionLength(AECableType cable) { return 4; }
}
