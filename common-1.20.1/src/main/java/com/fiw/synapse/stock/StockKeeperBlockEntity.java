package com.fiw.synapse.stock;

import java.util.List;

import com.fiw.synapse.SavedTags;
import com.fiw.synapse.admin.FeatureToggleManager;
import com.fiw.synapse.core.RuleOptions;
import com.fiw.synapse.core.Saturated;
import com.fiw.synapse.core.admin.FeatureId;
import com.fiw.synapse.grid.Ticking;
import com.fiw.synapse.machine.MemoryCards;
import com.fiw.synapse.machine.NetworkBlockEntity;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Containers;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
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

	public StockTrouble trouble(int row) {
		return runner.trouble(row);
	}

	public boolean lacksRoom() {
		return !outbox.isEmpty() && delivery.isRefused();
	}

	public DecompressionData form(int row) {
		return forms.get(row);
	}

	public long formRefreshCount() {
		return forms.refreshCount();
	}

	public ItemStore store() {
		return store;
	}

	@Override
	public void copySettings(CompoundTag card) {
		MemoryCards.Source.super.copySettings(card);
		StockContent.exportedRules.writeTo(card, rules.snapshot());
	}

	@Override
	public void pasteSettings(ItemStack stack, IMemoryCard card, Player player) {
		CompoundTag data = card.getData(stack);
		StockRules.Snapshot copied = StockContent.exportedRules.readFrom(data);
		if (copied == null) {
			MemoryCards.Source.super.pasteSettings(stack, card, player);
			return;
		}
		MemoryCardItem.importGenericSettings(this, data, player);
		restoreRules(copied);
		card.notifyUser(player, MemoryCardMessages.SETTINGS_LOADED);
	}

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
		return new TickingRequest(1, MAX_TICK_RATE, canSleep(), true);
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

	boolean begin(IGrid grid, IActionSource source, CraftStep step, int row) {
		return crafter.begin(grid, source, step, row, speedCards(), outbox);
	}

	private int speedCards() { return getInstalledUpgrades(AEItems.SPEED_CARD); }

	public boolean crafterBusy() { return crafter.isBusy(); }

	public int craftingRow() { return crafter.row(); }

	public int craftingPercent() { return crafter.percent(); }

	long coming(AEKey key) { return Saturated.add(crafter.coming(key), outbox.count(key)); }

	@Override
	public IUpgradeInventory getUpgrades() { return upgrades; }

	@Override
	public List<IPatternDetails> getAvailablePatterns() {
		return forms.patterns();
	}

	@Override
	public boolean pushPattern(IPatternDetails details, KeyCounter[] inputHolder) {
		IGrid grid = workingGrid();
		if (grid == null || isBusy() || !(details instanceof DecompressionPattern pattern)
				|| !forms.patterns().contains(pattern)) {
			return false;
		}
		int row = forms.rowOf(pattern.data());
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
	protected void saveAdditional(CompoundTag output) {
		super.saveAdditional(output);
		rules.save(output);
		SavedTags.write(output, "stored", StoredContents.CODEC, new StoredContents(store.entries()));
		SavedTags.write(output, "outbox", StoredContents.CODEC, new StoredContents(outbox.entries()));
		crafter.save(output);
		upgrades.writeToNBT(output, "upgrades");
	}

	@Override
	public void load(CompoundTag input) {
		super.load(input);
		rules.load(input);
		SavedTags.read(input, "stored", StoredContents.CODEC).ifPresent(saved -> store.load(saved.entries()));
		SavedTags.read(input, "outbox", StoredContents.CODEC).ifPresent(saved -> outbox.load(saved.entries()));
		crafter.load(input);
		upgrades.readFromNBT(input, "upgrades");
		delivery.loaded();
	}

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

	public boolean writeContentsToItem(ItemStack stack) {
		StoredContents combined = ItemStore.combine(store, outbox, crafter.held());
		if (combined == null) {
			return false;
		}
		StockContent.storedContents.set(stack, combined);
		return true;
	}

	public void readContentsFromItem(ItemStack stack) {
		StoredContents saved = StockContent.storedContents.get(stack);
		if (saved != null && !saved.entries().isEmpty()) {
			store.load(saved.entries());
			setChanged();
		}
	}

	@Override
	public AbstractContainerMenu createMenu(int containerId, Inventory inventory, Player player) {
		return new StockKeeperMenu(containerId, inventory, this);
	}
}
