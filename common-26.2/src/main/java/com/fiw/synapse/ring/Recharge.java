package com.fiw.synapse.ring;

import com.fiw.synapse.core.ring.RingSettings;
import com.fiw.synapse.grid.GridEnergy;
import com.fiw.synapse.ring.terminal.RingTerminal;

import appeng.items.tools.powered.powersink.AEBasePoweredItem;
import net.minecraft.world.item.ItemStack;

import appeng.api.config.Actionable;
import appeng.api.config.PowerMultiplier;

/** Recharge card: slowly moves network energy into the ring and its terminal while it is in range. */
public final class Recharge {
	private Recharge() {
	}

	/** Fills the ring and the terminal inside it. Returns the AE moved into the ring. */
	public static double charge(RingNetwork network, RingSettings settings) {
		double most = settings.rechargePerTick() * RingSettings.UPDATE_TICKS;
		ItemStack ring = network.ring().stack();
		double charged = MeRingItem.creative(ring) ? 0 : charge(network, ring, most);
		ItemStack terminal = RingTerminal.live(network.player());
		if (!terminal.isEmpty()) {
			charge(network, terminal, most);
		}
		return charged;
	}

	private static double charge(RingNetwork network, ItemStack stack, double most) {
		AEBasePoweredItem item = (AEBasePoweredItem) stack.getItem();
		double wanted = Math.min(item.getAEMaxPower(stack) - item.getAECurrentPower(stack), most);
		if (wanted <= 0) {
			return 0;
		}
		double drawn = GridEnergy.draw(network.grid().getEnergyService(), wanted, PowerMultiplier.ONE);
		item.injectAEPower(stack, drawn, Actionable.MODULATE);
		return drawn;
	}
}
