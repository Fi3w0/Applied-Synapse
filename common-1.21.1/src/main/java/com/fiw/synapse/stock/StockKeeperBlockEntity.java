package com.fiw.synapse.stock;

import com.fiw.synapse.SavedTags;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.core.HolderLookup;
import java.util.List;

import com.fiw.synapse.admin.FeatureToggleManager;
import com.fiw.synapse.core.RuleOptions;
import com.fiw.synapse.core.Saturated;
import com.fiw.synapse.core.admin.FeatureId;
import com.fiw.synapse.grid.Ticking;
import com.fiw.synapse.machine.MemoryCards;
import com.fiw.synapse.machine.NetworkBlockEntity;

import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Containers;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.level.block.state.BlockState;

import appeng.api.crafting.IPatternDetails;
import appeng.api.implementations.items.IMemoryCard;
import appeng.api.implementations.items.MemoryCardMessages;
import appeng.api.networking.GridFlags;
import appeng.api.networking.IGrid;
import appeng.api.networking.IGridNode;
import appeng.api.networking.crafting.ICraftingProvider;
import appeng.api.networking.security.IActionSource;
import appeng.api.networking.ticking.IGridTickable;
import appeng.api.networking.ticking.TickRateModulation;
import appeng.api.networking.ticking.TickingRequest;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.AEKey;
import appeng.api.stacks.KeyCounter;
import appeng.api.storage.IStorageMounts;
import appeng.api.storage.IStorageProvider;
import appeng.api.upgrades.IUpgradeInventory;
import appeng.api.upgrades.IUpgradeableObject;
import appeng.api.upgrades.UpgradeInventories;
import appeng.core.definitions.AEItems;
import appeng.items.tools.MemoryCardItem;

/**
 * The ME Stock Keeper on the network: looks at its rules on a timer, crafts with AE2 or with
 * its own slow crafter, mounts what it holds as storage and offers decompression patterns.
 */
public final class StockKeeperBlockEntity extends NetworkBlockEntity
		implements IGridTickable, ICraftingProvider, IStorageProvider, MenuProvider, IUpgradeableObject,
		MemoryCards.Source {
	public static final int UPGRADE_SLOTS = 4;
	private static final int MAX_TICK_RATE = 20;

	private final StockRules rules = new StockRules();
	private final CompressedForms forms = new CompressedForms();
	private final ItemStore store = new ItemStore(this);
	/** Decompressed items on their way out: a CPU only expects them after pushPattern returns. */
	private final ItemStore outbox = new ItemStore(this);
	private final BuiltInCrafter crafter = new BuiltInCrafter(this);
	private final IUpgradeInventory upgrades = UpgradeInventories.forMachine(StockContent.block.get(), UPGRADE_SLOTS,
			this::setChanged);
	private final RuleRunner runner = new RuleRunner(this);
	private int sinceCompression;
	private final OutboxDelivery delivery = new OutboxDelivery();

	public StockKeeperBlockEntity(BlockPos pos, BlockState state) {
		super(StockContent.blockEntity.get(), pos, state, 1);
		node().setFlags(GridFlags.REQUIRE_CHANNEL)
				.addService(IGridTickable.class, this)
				.addService(ICraftingProvider.class, this)
				.addService(IStorageProvider.class, this);
	}

	public StockRules rules() {
		return rules;
	}

	/** What keeps this row's rule from working, as of its last pass. */
	public StockTrouble trouble(int row) {
		return runner.trouble(row);
	}

	/** Items wait in the block because the network has no room for them. */
	public boolean lacksRoom() {
		return !outbox.isEmpty() && delivery.isRefused();
	}

	/** The compressed form found for a row, or null when the item has none. */
	public DecompressionData form(int row) {
		return forms.get(row);
	}

	/** Number of times this keeper re-evaluated compression recipes (for tests and diagnostics). */
	public long formRefreshCount() {
		return forms.refreshCount();
	}

	public ItemStore store() {
		return store;
	}

	@Override
	public void copySettings(DataComponentMap.Builder card) {
		MemoryCards.Source.super.copySettings(card);
		card.set(StockContent.exportedRules.get(), rules.snapshot());
	}

	/** The card of another machine may hold upgrades but no rules. */
	@Override
	public void pasteSettings(ItemStack stack, IMemoryCard card, Player player) {
		StockRules.Snapshot copied = stack.get(StockContent.exportedRules.get());
		if (copied == null) {
			MemoryCards.Source.super.pasteSettings(stack, card, player);
			return;
		}
		MemoryCardItem.importGenericSettings(this, stack.getComponents(), player);
		restoreRules(copied);
		card.notifyUser(player, MemoryCardMessages.SETTINGS_LOADED);
	}

	/** All rules at once, from a Memory Card. */
	public void restoreRules(StockRules.Snapshot snapshot) {
		rules.restore(snapshot);
		refreshForms();
		wakeIfNeeded();
		setChanged();
	}

	public void setRuleKey(int row, AEKey key) {
		if (rules.setKey(row, key)) {
			refreshForms();
			wakeIfNeeded();
			runner.forget(row);
			setChanged();
		}
	}

	public void setRuleItem(int row, AEItemKey item) {
		setRuleKey(row, item);
	}

	public void setRuleTarget(int row, int target) {
		rules.setTarget(row, target);
		runner.forget(row);
		setChanged();
	}

	public void setRuleOptions(int row, RuleOptions options) {
		rules.setOptions(row, options);
		runner.forget(row);
		setChanged();
	}

	/** Looks up what may have changed and tells the crafting service when patterns did. */
	private void refreshForms() {
		if (level instanceof ServerLevel server && forms.refresh(server, rules)) {
			ICraftingProvider.requestUpdate(node());
		}
	}

	private boolean canSleep() {
		return rules.isEmpty() && !crafter.isBusy() && outbox.isEmpty();
	}

	private void wakeIfNeeded() {
		if (!canSleep()) {
			Ticking.wake(node());
		}
	}

	@Override
	public TickingRequest getTickingRequest(IGridNode gridNode) {
		return new TickingRequest(1, MAX_TICK_RATE, canSleep());
	}

	@Override
	public TickRateModulation tickingRequest(IGridNode gridNode, int ticksSinceLastCall) {
		if (workingGrid() == null) {
			return TickRateModulation.IDLE;
		}
		if (canSleep()) {
			return TickRateModulation.SLEEP;
		}
		IGrid grid = gridNode.getGrid();
		sinceCompression += ticksSinceLastCall;
		delivery.pass(ticksSinceLastCall);
		deliver(grid);
		if (isRemoved()) {
			return TickRateModulation.SLEEP;
		}
		if (crafter.isBusy()) {
			CraftStep done = crafter.advance(Math.min(1, ticksSinceLastCall));
			if (done != null) {
				ItemStore into = done.keep() ? store : outbox;
				done.outputs().forEach(entry -> into.add(entry.key(), entry.amount()));
				delivery.askAgain();
				deliver(grid);
				sinceCompression = StockContent.settings.get().intervalTicks();
			}
			return TickRateModulation.URGENT;
		}
		// Drives in chunks that load later would look like missing items, to be unpacked or crafted.
		if (delivery.settled() && sinceCompression >= StockContent.settings.get().intervalTicks()) {
			sinceCompression = 0;
			runRules();
		}
		if (crafter.isBusy() || !outbox.isEmpty() && !delivery.waitsForRoom()) {
			return TickRateModulation.URGENT;
		}
		return canSleep() ? TickRateModulation.SLEEP : TickRateModulation.IDLE;
	}

	private void deliver(IGrid grid) {
		delivery.deliver(outbox, grid.getStorageService().getInventory(), IActionSource.ofMachine(this));
	}

	/** Runs one pass over all rules, if the node is active. */
	public void runRules() {
		if (!FeatureToggleManager.isEnabled(FeatureId.ME_STOCK_KEEPER)) {
			return;
		}
		IGrid grid = workingGrid();
		if (grid == null || !(level instanceof ServerLevel server)) {
			return;
		}
		refreshForms();
		runner.run(grid, server, IActionSource.ofMachine(this));
		if (crafter.isBusy()) {
			Ticking.alert(node());
		}
	}

	/** Takes the ingredients and the energy and starts one craft, or changes nothing. */
	boolean begin(IGrid grid, IActionSource source, CraftStep step, int row) {
		return crafter.begin(grid, source, step, row, speedCards(), outbox);
	}

	private int speedCards() { return getInstalledUpgrades(AEItems.SPEED_CARD); }

	public boolean crafterBusy() { return crafter.isBusy(); }

	/** The row the running craft serves, or -1 when idle. */
	public int craftingRow() { return crafter.row(); }

	public int craftingPercent() { return crafter.percent(); }

	/** What is made or waiting to leave and not yet on the network. */
	long coming(AEKey key) { return Saturated.add(crafter.coming(key), outbox.count(key)); }

	@Override
	public IUpgradeInventory getUpgrades() { return upgrades; }

	@Override
	public List<IPatternDetails> getAvailablePatterns() {
		return forms.patterns();
	}

	/** An AE2 CPU asks for a decompression: the same crafter does it, in the same time. */
	@Override
	public boolean pushPattern(IPatternDetails details, KeyCounter[] inputHolder) {
		IGrid grid = workingGrid();
		if (grid == null || isBusy() || !(details instanceof DecompressionPattern pattern)
				|| !forms.patterns().contains(pattern)) {
			return false;
		}
		int row = forms.rowOf(pattern.data());
		// The CPU has already taken the compressed item out of the network.
		if (!crafter.startPaid(grid, CraftStep.uncompress(pattern.data()), row, speedCards())) {
			return false;
		}
		Ticking.alert(node());
		return true;
	}

	public boolean isOutboxFull() { return outbox.totalAmount() >= 4096; }

	@Override
	public boolean isBusy() { return crafter.isBusy() || isOutboxFull(); }

	@Override
	protected void onNodeCreated() {
		refreshForms();
	}

	@Override
	protected void onNodeStateChanged() {
		IStorageProvider.requestUpdate(node());
		ICraftingProvider.requestUpdate(node());
		super.onNodeStateChanged();
		if (node().isActive()) {
			wakeIfNeeded();
		}
	}

	@Override
	public void mountInventories(IStorageMounts mounts) {
		if (node().isOnline()) {
			mounts.mount(store);
		}
	}

	@Override
	protected void saveAdditional(CompoundTag output, HolderLookup.Provider registries) {
		super.saveAdditional(output, registries);
		rules.save(output, registries);
		SavedTags.write(output, registries, "stored", StoredContents.CODEC, new StoredContents(store.entries()));
		SavedTags.write(output, registries, "outbox", StoredContents.CODEC, new StoredContents(outbox.entries()));
		crafter.save(output, registries);
		upgrades.writeToNBT(output, "upgrades", registries);
	}

	@Override
	protected void loadAdditional(CompoundTag input, HolderLookup.Provider registries) {
		super.loadAdditional(input, registries);
		rules.load(input, registries);
		SavedTags.read(input, registries, "stored", StoredContents.CODEC).ifPresent(saved -> store.load(saved.entries()));
		SavedTags.read(input, registries, "outbox", StoredContents.CODEC).ifPresent(saved -> outbox.load(saved.entries()));
		crafter.load(input, registries);
		upgrades.readFromNBT(input, "upgrades", registries);
		delivery.loaded();
	}

	/** Speed Cards drop as items. Stored items and ingredients travel on the dropped block. */
	void dropCards(BlockPos pos) {
		if (level != null) {
			for (int slot = 0; slot < upgrades.size(); slot++) {
				ItemStack card = upgrades.getStackInSlot(slot);
				if (!card.isEmpty()) {
					Containers.dropItemStack(level, pos.getX(), pos.getY(), pos.getZ(), card.copy());
					upgrades.setItemDirect(slot, ItemStack.EMPTY);
				}
			}
		}
	}

	/** Contents travel with the dropped block, so breaking it loses nothing. */
	@Override
	protected void collectImplicitComponents(DataComponentMap.Builder components) {
		super.collectImplicitComponents(components);
		StoredContents combined = ItemStore.combine(store, outbox, crafter.held());
		if (combined != null) {
			components.set(StockContent.storedContents.get(), combined);
		}
	}

	@Override
	protected void applyImplicitComponents(DataComponentInput components) {
		super.applyImplicitComponents(components);
		StoredContents saved = components.get(StockContent.storedContents.get());
		if (saved != null) {
			store.load(saved.entries());
		}
	}

	@Override
	public void removeComponentsFromTag(CompoundTag output) {
		output.remove("stored");
		output.remove("outbox");
		BuiltInCrafter.discard(output);
	}

	@Override
	public AbstractContainerMenu createMenu(int containerId, Inventory inventory, Player player) {
		return new StockKeeperMenu(containerId, inventory, this);
	}
}
