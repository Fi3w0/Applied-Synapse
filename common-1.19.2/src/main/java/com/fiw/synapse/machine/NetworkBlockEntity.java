package com.fiw.synapse.machine;

import com.fiw.synapse.SavedTags;
import org.jetbrains.annotations.Nullable;

import com.fiw.synapse.admin.FeatureToggleManager;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.Container;
import net.minecraft.world.Nameable;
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
public abstract class NetworkBlockEntity extends BlockEntity implements IInWorldGridNodeHost, IActionHost, Nameable {
	private final IManagedGridNode node;
	@Nullable
	private Component customName;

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

	@Nullable
	public final IGrid workingGrid() {
		return level != null && level.shouldTickBlocksAt(worldPosition) ? activeGrid() : null;
	}

	public final boolean keepsChanges() {
		return level != null && level.isLoaded(worldPosition);
	}

	protected void onNodeCreated() {
	}

	protected void onNodeStateChanged() {
		MachineBlock.showPowered(this, node.isActive());
	}

	public void setCustomName(@Nullable Component name) {
		this.customName = name;
	}

	@Override
	@Nullable
	public Component getCustomName() {
		return customName;
	}

	@Override
	public Component getName() {
		return customName != null ? customName : getBlockState().getBlock().getName();
	}

	@Override
	public Component getDisplayName() {
		return getName();
	}

	public final boolean isUsableBy(Player player) {
		return player.isAlive() && !player.isSpectator() && level == player.level && !isRemoved()
				&& Near.to(this, player)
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

	/** Forge calls this by its name, on Fabric our own event does. */
	public void onChunkUnloaded() {
		node.destroy();
	}

	@Override
	protected void saveAdditional(CompoundTag output) {
		super.saveAdditional(output);
		node.saveToNBT(output);
		if (customName != null) {
			output.putString("CustomName", Component.Serializer.toJson(customName));
		}
	}

	@Override
	public void load(CompoundTag input) {
		super.load(input);
		if (node.getNode() == null) {
			// A command can load a block that is already on its network, and AE2 12 refuses that.
			node.loadFromNBT(input);
		}
		if (input.contains("CustomName", CompoundTag.TAG_STRING)) {
			customName = SavedTags.readText(input, "CustomName");
		} else {
			customName = null;
		}
	}

	private enum Listener implements IGridNodeListener<NetworkBlockEntity> {
		INSTANCE;

		/** AE2's own Security Station threw the block off its network. */
		@Override
		public void onSecurityBreak(NetworkBlockEntity owner, IGridNode gridNode) {
			owner.level.destroyBlock(owner.worldPosition, true);
		}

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
