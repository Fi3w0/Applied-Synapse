package com.fiw.synapse.security;

import com.fiw.synapse.SavedTags;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.core.HolderLookup;
import java.util.List;
import java.util.UUID;

import org.jetbrains.annotations.Nullable;

import com.fiw.synapse.core.security.AccessLog;
import com.fiw.synapse.core.security.LogEntry;
import com.fiw.synapse.core.security.TrustList;
import com.fiw.synapse.machine.NetworkBlockEntity;

import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.level.block.state.BlockState;

import appeng.api.networking.IGrid;
import appeng.api.networking.IGridNode;
import appeng.api.stacks.AEKey;
import appeng.hooks.ticking.TickHandler;

/**
 * The ME Security Station: holds the owner, the trusted list and the newest access log lines
 * of the network it guards. The guarding itself is done by {@link NetworkGuardService}.
 */
public final class SecurityStationBlockEntity extends NetworkBlockEntity implements MenuProvider {
	public enum Status {
		/** Placed without a player, so it has no owner and guards nothing. */
		NO_OWNER,
		/** Not on a network yet. */
		OFFLINE,
		/** Another station on the same network was placed first and guards it. */
		STANDBY,
		GUARDING
	}

	private final AccessLog<AEKey> log;
	@Nullable
	private TrustList trust;
	private UUID key = UUID.randomUUID();
	private long placedAt;
	private boolean admitPending;
	private boolean lockdown;
	private int version;
	private boolean unloading;

	public SecurityStationBlockEntity(BlockPos pos, BlockState state) {
		super(SecurityContent.blockEntity.get(), pos, state, 2);
		log = new AccessLog<>(() -> SecurityContent.settings.get().stationLog(),
				() -> SecurityContent.settings.get().mergeMillis());
	}

	/**
	 * Makes the placer the owner. Every device on the network when the station first joins it
	 * stays connected; see {@link NetworkGuardService}.
	 */
	public void placedBy(Player player) {
		trust = new TrustList(player.getUUID(), player.getGameProfile().getName());
		key = UUID.randomUUID();
		placedAt = System.currentTimeMillis();
		admitPending = true;
		node().setOwningPlayer(player);
		changed();
	}

	@Override
	public void onChunkUnloaded() {
		unloading = true;
		super.onChunkUnloaded();
	}

	/**
	 * When the station is taken away, not just its chunk, what it kept out may join again. Spatial IO takes it
	 * without breaking the block, so only this is told.
	 */
	@Override
	public void setRemoved() {
		if (!unloading && !isRemoved() && level instanceof ServerLevel && trust != null) {
			List<IGridNode> devices = LinkRestorer.devices(node().getNode());
			TickHandler.instance().addCallable(level, () -> LinkRestorer.restore(devices));
		}
		super.setRemoved();
	}

	@Nullable
	public TrustList trust() {
		return trust;
	}

	/** Identifies this placement; devices admitted by it carry the key. */
	public UUID key() {
		return key;
	}

	public long placedAt() {
		return placedAt;
	}

	/** True once after placement, when the station should admit what is already there. */
	boolean takeAdmission() {
		if (!admitPending) {
			return false;
		}
		admitPending = false;
		setChanged();
		return true;
	}

	public boolean isOwner(Player player) {
		return trust != null && trust.isOwner(player.getUUID());
	}

	/** The owner and server operators manage the station. */
	public boolean mayManage(Player player) {
		return isOwner(player) || GuardRules.isAdmin(player);
	}

	public TrustList.AddResult addTrusted(UUID player, String name) {
		if (trust == null) {
			return TrustList.AddResult.FULL;
		}
		TrustList.AddResult result = trust.add(player, name);
		changed();
		if (result == TrustList.AddResult.ADDED) {
			LinkRestorer.restore(LinkRestorer.devices(node().getNode()));
		}
		return result;
	}

	/** A player used the network: a member who changed their name is shown under the new one. */
	public void seen(Player player) {
		if (trust != null && trust.seen(player.getUUID(), player.getGameProfile().getName())) {
			changed();
		}
	}

	public void removeTrusted(UUID player) {
		if (trust != null && trust.remove(player)) {
			changed();
		}
	}

	/** When true, only the owner can use any terminal or device on the guarded network. */
	public boolean isLockdown() {
		return lockdown;
	}

	public void setLockdown(boolean lockdown) {
		if (this.lockdown != lockdown) {
			this.lockdown = lockdown;
			changed();
		}
	}

	public AccessLog<AEKey> log() {
		return log;
	}

	public void record(LogEntry<AEKey> entry) {
		log.add(entry);
		setChanged();
	}

	public void setCraftState(UUID craftId, LogEntry.CraftState state) {
		if (log.setCraftState(craftId, state)) {
			setChanged();
		}
	}

	/** Changes with every edit of the trust list or the lockdown, so open screens know to refresh. The log has its own. */
	public int version() {
		return version;
	}

	public Status status() {
		if (trust == null) {
			return Status.NO_OWNER;
		}
		IGrid grid = node().getGrid();
		if (grid == null) {
			return Status.OFFLINE;
		}
		return NetworkGuard.of(grid).station() == this ? Status.GUARDING : Status.STANDBY;
	}

	private void changed() {
		version++;
		setChanged();
	}

	@Override
	protected void saveAdditional(CompoundTag output, HolderLookup.Provider registries) {
		super.saveAdditional(output, registries);
		SavedTags.write(output, registries, "trust", LogCodecs.TRUST, trust);
		SavedTags.write(output, registries, "key", UUIDUtil.CODEC, key);
		output.putLong("placed", placedAt);
		output.putBoolean("admit", admitPending);
		output.putBoolean("lockdown", lockdown);
		SavedTags.write(output, registries, "log", LogCodecs.ENTRIES, log.lines());
	}

	@Override
	protected void loadAdditional(CompoundTag input, HolderLookup.Provider registries) {
		super.loadAdditional(input, registries);
		trust = SavedTags.read(input, registries, "trust", LogCodecs.TRUST).orElse(null);
		key = SavedTags.read(input, registries, "key", UUIDUtil.CODEC).orElseGet(UUID::randomUUID);
		placedAt = input.getLong("placed");
		admitPending = input.getBoolean("admit");
		lockdown = input.getBoolean("lockdown");
		log.load(SavedTags.read(input, registries, "log", LogCodecs.ENTRIES).orElse(List.of()));
	}

	@Override
	public AbstractContainerMenu createMenu(int containerId, Inventory inventory, Player player) {
		return new StationMenu(containerId, inventory, this);
	}
}
