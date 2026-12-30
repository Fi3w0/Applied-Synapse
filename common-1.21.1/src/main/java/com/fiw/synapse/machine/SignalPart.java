package com.fiw.synapse.machine;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.core.HolderLookup;
import org.jetbrains.annotations.Nullable;

import com.fiw.synapse.codec.SavedKeys;
import com.fiw.synapse.core.AnalogSignal;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.phys.Vec3;

import appeng.api.networking.ticking.IGridTickable;
import appeng.api.parts.IPartItem;
import appeng.api.stacks.AEKey;
import appeng.api.util.AECableType;
import appeng.helpers.IConfigInvHost;
import appeng.menu.MenuOpener;
import appeng.menu.locator.MenuLocators;
import appeng.parts.AEBasePart;
import appeng.util.ConfigInventory;
import appeng.util.Platform;

/**
 * A cable part that gives a redstone signal from 0 to 15 and has one filter slot. AE2's own base for
 * level emitters only knows on and off. Like those it needs no channel. The signal is worked out on
 * the server; the client only learns its strength for the model.
 */
public abstract class SignalPart extends AEBasePart implements IGridTickable, IConfigInvHost {
	protected static final int MAX_SIGNAL = AnalogSignal.MAX;

	private final ConfigInventory config = ConfigInventory.configTypes(1).changeListener(this::filterChanged).build();
	private int signal;
	private int clientSignal;
	private boolean loading;

	protected SignalPart(IPartItem<?> partItem) {
		super(partItem);
		getMainNode().setFlags();
		getMainNode().addService(IGridTickable.class, this);
	}

	/** AE2 leaves saving to the part: with the same signal as before nothing else marks the chunk. */
	private void filterChanged() {
		if (!loading && !isClientSide() && getHost() != null) {
			getHost().markForSave();
		}
		onFilterChanged();
	}

	protected abstract void onFilterChanged();

	protected abstract MenuType<?> menu();

	@Override
	public final ConfigInventory getConfig() {
		return config;
	}

	/** What the filter slot holds, or null. */
	@Nullable
	protected final AEKey filterKey() {
		return config.getKey(0);
	}

	/** The redstone strength sent out now, on either side. */
	protected final int signal() {
		return isClientSide() ? clientSignal : signal;
	}

	/** Sends out a new strength and tells the client and the blocks around, if it is a new one. */
	protected final void setSignal(int next) {
		if (isClientSide() || next == signal) {
			return;
		}
		signal = next;
		var host = getHost();
		if (host == null) {
			return;
		}
		host.markForUpdate();
		host.markForSave();
		var be = host.getBlockEntity();
		if (be != null && !be.isRemoved() && be.getLevel() != null) {
			Platform.notifyBlocksOfNeighbors(be.getLevel(), be.getBlockPos());
			Platform.notifyBlocksOfNeighbors(be.getLevel(), be.getBlockPos().relative(getSide()));
		}
	}

	/** The world was saved with this signal in it: only a change from it tells the blocks around. */
	protected final void loadSignal(int saved) {
		signal = Math.clamp(saved, 0, MAX_SIGNAL);
	}

	@Override
	public final int isProvidingStrongPower() {
		return signal();
	}

	@Override
	public final int isProvidingWeakPower() {
		return signal();
	}

	@Override
	public final boolean canConnectRedstone() {
		return true;
	}

	@Override
	public final boolean onUseWithoutItem(Player player, Vec3 pos) {
		if (player.isSpectator()) {
			return false;
		}
		if (!isClientSide()) {
			MenuOpener.open(menu(), player, MenuLocators.forPart(this));
		}
		return true;
	}

	@Override
	public void writeToStream(RegistryFriendlyByteBuf data) {
		super.writeToStream(data);
		data.writeByte(signal);
	}

	@Override
	public boolean readFromStream(RegistryFriendlyByteBuf data) {
		boolean changed = super.readFromStream(data);
		int before = clientSignal;
		clientSignal = data.readByte();
		return changed || before != clientSignal;
	}

	@Override
	public void writeVisualStateToNBT(CompoundTag output) {
		super.writeVisualStateToNBT(output);
		output.putInt("signal", signal());
	}

	@Override
	public void readVisualStateFromNBT(CompoundTag input) {
		super.readVisualStateFromNBT(input);
		clientSignal = input.getInt("signal");
	}

	@Override
	public void readFromNBT(CompoundTag input, HolderLookup.Provider registries) {
		super.readFromNBT(input, registries);
		loading = true;
		SavedKeys.readConfig(config, input, "config", registries);
		loading = false;
	}

	@Override
	public void writeToNBT(CompoundTag output, HolderLookup.Provider registries) {
		super.writeToNBT(output, registries);
		config.writeToChildTag(output, "config", registries);
	}

	@Override
	public final float getCableConnectionLength(AECableType cable) {
		return 16;
	}

	@Override
	public final AECableType getDesiredConnectionType() {
		return AECableType.SMART;
	}

	@Override
	protected final boolean shouldSendPowerStateToClient() {
		return false;
	}

	@Override
	protected final boolean shouldSendMissingChannelStateToClient() {
		return false;
	}
}
