package com.fiw.synapse.mixin;

import com.fiw.synapse.ring.Rings;
import com.fiw.synapse.ring.terminal.RingTerminal;
import com.fiw.synapse.ring.terminal.RingTerminalHost;
import com.fiw.synapse.ring.terminal.RingTerminalLocator;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import appeng.api.implementations.blockentities.IWirelessAccessPoint;
import appeng.api.implementations.menuobjects.ItemMenuHost;
import appeng.helpers.WirelessTerminalMenuHost;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;

/** The terminal in a ring reaches as far as the ring: with a Signal Card, any access point of the network. */
@Mixin(WirelessTerminalMenuHost.class)
abstract class WirelessTerminalReachMixin extends ItemMenuHost implements RingTerminalHost {
	/** Blocks from the access point that the terminal pays for. As at that distance, the Recharge Card keeps up. */
	@Unique
	private static final double SIGNAL_DISTANCE = 32;
	@Unique
	private boolean synapse$ring;
	@Shadow(remap = false)
	private double sqRange;
	@Shadow(remap = false)
	private double currentDistanceFromGrid;

	private WirelessTerminalReachMixin(Player player, Integer slot, ItemStack stack) {
		super(player, slot, stack);
	}

	@Override
	public void synapse$inRing() {
		synapse$ring = true;
	}

	@Inject(method = "testWap", at = @At("RETURN"), cancellable = true, remap = false)
	private void synapse$signalCard(IWirelessAccessPoint accessPoint, CallbackInfoReturnable<Boolean> info) {
		if (synapse$ring && !info.getReturnValue() && currentDistanceFromGrid == Double.MAX_VALUE
				&& accessPoint.isActive() && RingTerminal.signal(Rings.peek(getPlayer()))) {
			sqRange = SIGNAL_DISTANCE * SIGNAL_DISTANCE;
			currentDistanceFromGrid = SIGNAL_DISTANCE;
			info.setReturnValue(true);
		}
	}

	/** The screen closes when the ring, or the terminal in it, is gone. */
	@Inject(method = "onBroadcastChanges", at = @At("HEAD"), cancellable = true, remap = false)
	private void synapse$ringGone(AbstractContainerMenu menu, CallbackInfoReturnable<Boolean> info) {
		if (synapse$ring && !isClientSide() && RingTerminalLocator.INSTANCE.locateItem(getPlayer()) != getItemStack()) {
			info.setReturnValue(false);
		}
	}
}
