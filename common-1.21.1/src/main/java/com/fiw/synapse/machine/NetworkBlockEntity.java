package com.fiw.synapse.machine;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.core.HolderLookup;
import org.jetbrains.annotations.Nullable;

import com.fiw.synapse.admin.FeatureToggleManager;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

import appeng.api.networking.GridHelper;
import appeng.api.networking.IGrid;
import appeng.api.networking.IGridNode;
import appeng.api.networking.IGridNodeListener;
import appeng.api.networking.IInWorldGridNodeHost;
import appeng.api.networking.IManagedGridNode;
import appeng.api.networking.security.IActionHost;
import appeng.api.util.AECableType;

/**
 * A block of ours that is one device on an ME network. It keeps the grid node: joined on the
 * first tick, left when the block goes or its chunk unloads, and saved with the block.
 * Subclasses add their flags and services to {@link #node()} in their constructor.
 */
public abstract class NetworkBlockEntity extends BlockEntity implements IInWorldGridNodeHost, IActionHost {
	private final IManagedGridNode node;

	protected NetworkBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state, double idlePower) {
		super(type, pos, state);
		node = GridHelper.createManagedNode(this, Listener.INSTANCE)
				.setInWorldNode(true)
				.setTagName("node")
				.setIdlePowerUsage(idlePower)
				.setVisualRepresentation(state.getBlock());
	}

	public final IManagedGridNode node() {
		return node;
	}

	/** The network while this block has power and its channel, else null. */
	@Nullable
	public final IGrid activeGrid() {
		return node.isActive() ? node.getGrid() : null;
	}

	/**
	 * {@link #activeGrid} for work that moves items by itself: null as well where Minecraft lets no block work.
	 * Such a chunk may be on its way out, and being loaded is no proof of the opposite: any look at a block in it
	 * loads it again for a tick, while the chunk of the drive beside it no longer notes what is taken.
	 */
	@Nullable
	public final IGrid workingGrid() {
		return level != null && level.shouldTickBlocksAt(worldPosition) ? activeGrid() : null;
	}

	/**
	 * Whether what changes here is still saved. A chunk nobody needs stays in memory until the server has time
	 * to unload it. Its network goes on, but Minecraft no longer notes changes in it: items moved then would be
	 * back in their old place, or gone, when it loads again.
	 */
	public final boolean keepsChanges() {
		return level != null && level.isLoaded(worldPosition);
	}

	/** Runs once the node has joined the world, on the first tick after loading. */
	protected void onNodeCreated() {
	}

	/** Runs when power, channel or network boot state change. Shows it on the lamps. */
	protected void onNodeStateChanged() {
		MachineBlock.showPowered(this, node.isActive());
	}

	/** The name from an anvil, else the block's own. Vanilla keeps it among the components. */
	public Component getDisplayName() {
		Component custom = components().get(DataComponents.CUSTOM_NAME);
		return custom != null ? custom : getBlockState().getBlock().getName();
	}

	/**
	 * Whether a player may keep a screen of this block open: alive and in reach, the block still there, and
	 * not switched off by an admin. Whose network it is, {@code GuardRules} decides.
	 */
	public final boolean isUsableBy(Player player) {
		return player.isAlive() && !player.isSpectator() && level == player.level() && !isRemoved()
				&& Container.stillValidBlockEntity(this, player)
				&& (level.isClientSide() || FeatureToggleManager.isBlockEnabled(getBlockState().getBlock()));
	}

	@Override
	@Nullable
	public IGridNode getGridNode(Direction direction) {
		return node.getNode();
	}

	@Override
	@Nullable
	public IGridNode getActionableNode() {
		return node.getNode();
	}

	@Override
	public AECableType getCableConnectionType(Direction direction) {
		return AECableType.SMART;
	}

	@Override
	public void clearRemoved() {
		super.clearRemoved();
		GridHelper.onFirstTick(this, machine -> {
			machine.node.create(machine.level, machine.worldPosition);
			machine.onNodeCreated();
		});
	}

	@Override
	public void setRemoved() {
		super.setRemoved();
		node.destroy();
	}

	@Override
	public void onChunkUnloaded() {
		super.onChunkUnloaded();
		node.destroy();
	}

	@Override
	protected void saveAdditional(CompoundTag output, HolderLookup.Provider registries) {
		super.saveAdditional(output, registries);
		node.saveToNBT(output);
	}

	@Override
	protected void loadAdditional(CompoundTag input, HolderLookup.Provider registries) {
		super.loadAdditional(input, registries);
		node.loadFromNBT(input);
	}

	private enum Listener implements IGridNodeListener<NetworkBlockEntity> {
		INSTANCE;

		@Override
		public void onSaveChanges(NetworkBlockEntity owner, IGridNode gridNode) {
			owner.setChanged();
		}

		@Override
		public void onStateChanged(NetworkBlockEntity owner, IGridNode gridNode, State state) {
			owner.onNodeStateChanged();
		}
	}
}
