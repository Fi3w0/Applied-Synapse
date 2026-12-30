package com.fiw.synapse.holo;

import com.fiw.synapse.SavedTags;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

import org.jetbrains.annotations.Nullable;

import com.fiw.synapse.admin.FeatureToggleManager;
import com.fiw.synapse.codec.LightKeys;
import com.fiw.synapse.core.Saturated;
import com.fiw.synapse.core.TopAmounts;
import com.fiw.synapse.core.admin.FeatureId;
import com.fiw.synapse.machine.MemoryCards;
import com.fiw.synapse.machine.NetworkBlockEntity;
import com.fiw.synapse.security.NetworkGuard;

import it.unimi.dsi.fastutil.objects.Object2LongMap;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.Nameable;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

import appeng.api.config.Settings;
import appeng.api.config.SortDir;
import appeng.api.config.SortOrder;
import appeng.api.config.ViewItems;
import appeng.api.networking.GridFlags;
import appeng.api.networking.IGrid;
import appeng.api.stacks.AEKey;
import appeng.api.storage.ILinkStatus;
import appeng.api.storage.ITerminalHost;
import appeng.api.storage.MEStorage;
import appeng.api.storage.SupplierStorage;
import appeng.api.util.IConfigManager;
import appeng.api.util.KeyTypeSelection;
import appeng.api.util.KeyTypeSelectionHost;
import appeng.menu.ISubMenu;
import appeng.menu.MenuOpener;
import appeng.menu.me.common.MEStorageMenu;

/**
 * Block entity of the ME Holo Terminal: a channel-using {@link ITerminalHost} that opens AE2's
 * terminal screen and periodically syncs a small preview of the network's top stored items for
 * the floating hologram renderer.
 */
public final class HoloTerminalBlockEntity extends NetworkBlockEntity
		implements ITerminalHost, KeyTypeSelectionHost, Nameable, MemoryCards.Source {
	/** Maximum number of live item icons projected on the floating hologram grid. */
	public static final int PREVIEW_SLOTS = 6;
	private static final int SYNC_INTERVAL = 20;
	private static final Map<IGrid, Long> PREVIEW_SCANS = new WeakHashMap<>();
	private static final Map<IGrid, CachedPreview> PREVIEW_CACHE = new WeakHashMap<>();

	private record CachedPreview(long gameTime, int totalTypes, List<AEKey> preview) {
	}

	/** Number of full cached-inventory preview scans executed for {@code grid} (for tests and diagnostics). */
	public static long previewScanCount(IGrid grid) {
		return PREVIEW_SCANS.getOrDefault(grid, 0L);
	}

	public static void clearCache() {
		PREVIEW_CACHE.clear();
		PREVIEW_SCANS.clear();
	}

	private static CachedPreview previewOf(IGrid grid, long gameTime) {
		CachedPreview cached = PREVIEW_CACHE.get(grid);
		if (cached != null && gameTime >= cached.gameTime() && gameTime - cached.gameTime() < SYNC_INTERVAL) {
			return cached;
		}
		PREVIEW_SCANS.merge(grid, 1L, Long::sum);
		var inventory = grid.getStorageService().getCachedInventory();
		CachedPreview fresh;
		if (inventory.isEmpty()) {
			fresh = new CachedPreview(gameTime, 0, List.of());
		} else {
			TopAmounts<AEKey> top = new TopAmounts<>(PREVIEW_SLOTS);
			for (Object2LongMap.Entry<AEKey> entry : inventory) {
				top.offer(entry.getKey(), Saturated.wrapped(entry.getLongValue()));
			}
			fresh = new CachedPreview(gameTime, top.offered(), top.keys());
		}
		PREVIEW_CACHE.put(grid, fresh);
		return fresh;
	}

	private final IConfigManager configManager;
	private final KeyTypeSelection keyTypeSelection = new KeyTypeSelection(this::setChanged, type -> true);

	private List<AEKey> preview = List.of();
	private int totalTypes;
	private boolean lockdown;
	private int tickCounter;

	public HoloTerminalBlockEntity(BlockPos pos, BlockState state) {
		super(HoloContent.blockEntity.get(), pos, state, 1);
		configManager = IConfigManager.builder((Runnable) this::setChanged)
				.registerSetting(Settings.SORT_BY, SortOrder.NAME)
				.registerSetting(Settings.VIEW_MODE, ViewItems.ALL)
				.registerSetting(Settings.SORT_DIRECTION, SortDir.ASCENDING)
				.build();
		node().setFlags(GridFlags.REQUIRE_CHANNEL);
	}

	/** The lamps also follow the admin toggle, so the next tick sets them. */
	@Override
	protected void onNodeStateChanged() {
		tickCounter = SYNC_INTERVAL;
	}

	static void serverTick(Level level, BlockPos pos, BlockState state, HoloTerminalBlockEntity terminal) {
		terminal.syncVisuals(level, pos, state);
	}

	private void syncVisuals(Level level, BlockPos pos, BlockState state) {
		boolean active = node().isActive() && FeatureToggleManager.isEnabled(FeatureId.HOLO_TERMINAL);
		if (state.getValue(HoloTerminalBlock.POWERED) != active) {
			level.setBlock(pos, state.setValue(HoloTerminalBlock.POWERED, active), Block.UPDATE_ALL);
			tickCounter = SYNC_INTERVAL;
		}
		if (++tickCounter < SYNC_INTERVAL) {
			return;
		}
		tickCounter = 0;
		if (!active && preview.isEmpty() && totalTypes == 0 && !lockdown) {
			return;
		}
		List<AEKey> nextPreview = List.of();
		int nextTotal = 0;
		boolean nextLockdown = false;
		IGrid grid = activeGrid();
		if (active && grid != null) {
			NetworkGuard guard = NetworkGuard.of(grid);
			nextLockdown = guard != null && guard.isLockdown();
			if (!nextLockdown) {
				CachedPreview snapshot = previewOf(grid, level.getGameTime());
				nextTotal = snapshot.totalTypes();
				nextPreview = snapshot.preview().stream()
						.map(key -> LightKeys.of(key, level.registryAccess())).toList();
			}
		}
		if (!nextPreview.equals(preview) || nextTotal != totalTypes || nextLockdown != lockdown) {
			preview = nextPreview;
			totalTypes = nextTotal;
			lockdown = nextLockdown;
			BlockState now = level.getBlockState(pos);
			level.sendBlockUpdated(pos, now, now, Block.UPDATE_CLIENTS);
		}
	}

	public List<AEKey> preview() {
		return preview;
	}

	public int totalTypes() {
		return totalTypes;
	}

	public boolean isLockdown() {
		return lockdown;
	}

	@Override
	public Component getName() {
		return getDisplayName();
	}

	@Override
	@Nullable
	public Component getCustomName() {
		return components().get(DataComponents.CUSTOM_NAME);
	}

	@Override
	public MEStorage getInventory() {
		return new SupplierStorage(() -> {
			IGrid grid = FeatureToggleManager.isEnabled(FeatureId.HOLO_TERMINAL) ? activeGrid() : null;
			return grid != null ? grid.getStorageService().getInventory() : null;
		});
	}

	@Override
	public ILinkStatus getLinkStatus() {
		return ILinkStatus.ofManagedNode(node());
	}

	@Override
	public IConfigManager getConfigManager() {
		return configManager;
	}

	@Override
	public KeyTypeSelection getKeyTypeSelection() {
		return keyTypeSelection;
	}

	@Override
	public void returnToMainMenu(Player player, ISubMenu subMenu) {
		MenuOpener.returnTo(MEStorageMenu.TYPE, player, subMenu.getLocator());
	}

	@Override
	public ItemStack getMainMenuIcon() {
		return new ItemStack(HoloContent.block.get());
	}

	@Override
	protected void saveAdditional(CompoundTag output, HolderLookup.Provider registries) {
		super.saveAdditional(output, registries);
		configManager.writeToNBT(output, registries);
		keyTypeSelection.writeToNBT(output);
		SavedTags.write(output, registries, "preview", AEKey.CODEC.listOf(), preview);
		output.putInt("totalTypes", totalTypes);
		output.putBoolean("lockdown", lockdown);
	}

	@Override
	protected void loadAdditional(CompoundTag input, HolderLookup.Provider registries) {
		super.loadAdditional(input, registries);
		configManager.readFromNBT(input, registries);
		keyTypeSelection.readFromNBT(input, registries);
		preview = SavedTags.read(input, registries, "preview", AEKey.CODEC.listOf()).orElse(List.of());
		totalTypes = input.getInt("totalTypes");
		lockdown = input.getBoolean("lockdown");
	}

	@Override
	public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
		return saveCustomOnly(registries);
	}

	@Override
	@Nullable
	public Packet<ClientGamePacketListener> getUpdatePacket() {
		return ClientboundBlockEntityDataPacket.create(this);
	}
}
