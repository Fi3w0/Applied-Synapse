package com.fiw.synapse.machine;

import org.jetbrains.annotations.Nullable;

import com.fiw.synapse.codec.SavedKeys;
import com.fiw.synapse.core.AnalogSignal;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.InteractionHand;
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

	private final ConfigInventory config = ConfigInventory.configTypes(1, this::filterChanged);
	private int signal;
	private int clientSignal;
	private boolean loading;

	protected SignalPart(IPartItem<?> partItem) {
		super(partItem);
		getMainNode().setFlags();
		getMainNode().addService(IGridTickable.class, this);
	}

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

	@Nullable
	protected final AEKey filterKey() {
		return config.getKey(0);
	}

	protected final int signal() {
		return isClientSide() ? clientSignal : signal;
	}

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

	protected final void loadSignal(int saved) {
		signal = Math.max(0, Math.min(MAX_SIGNAL, saved));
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
	public final boolean onPartActivate(Player player, InteractionHand hand, Vec3 pos) {
		if (player.isSpectator()) {
			return false;
		}
		if (!isClientSide()) {
			MenuOpener.open(menu(), player, MenuLocators.forPart(this));
		}
		return true;
	}

	@Override
	public void writeToStream(FriendlyByteBuf data) {
		super.writeToStream(data);
		data.writeByte(signal);
	}

	@Override
	public boolean readFromStream(FriendlyByteBuf data) {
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
	public void readFromNBT(CompoundTag input) {
		super.readFromNBT(input);
		loading = true;
		SavedKeys.readConfig(config, input, "config");
		loading = false;
	}

	@Override
	public void writeToNBT(CompoundTag output) {
		super.writeToNBT(output);
		config.writeToChildTag(output, "config");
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
