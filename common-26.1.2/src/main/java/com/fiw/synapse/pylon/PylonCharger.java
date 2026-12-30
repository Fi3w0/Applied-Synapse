package com.fiw.synapse.pylon;

import java.util.List;

import com.fiw.synapse.core.ring.PylonSettings;
import com.fiw.synapse.grid.GridEnergy;
import com.fiw.synapse.ring.Rings;
import com.fiw.synapse.ring.WornStack;

import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

import appeng.api.config.Actionable;
import appeng.api.config.PowerMultiplier;
import appeng.api.implementations.items.IAEItemPowerStorage;
import appeng.api.networking.energy.IEnergyService;

/**
 * Charges what a player carries: every AE2 battery item in the inventory (rings, wireless
 * terminals, portable cells, the color applicator and the rest), the ring slot and Curios
 * slots. Energy comes from the network, one AE for one AE.
 */
final class PylonCharger {
	private PylonCharger() {
	}

	/** Returns the AE moved into the player's items. */
	static double charge(Player player, IEnergyService energy, PylonSettings settings, int ticks) {
		double moved = 0;
		var inventory = player.getInventory();
		for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
			moved += chargeOne(inventory.getItem(slot), energy, settings, ticks);
		}
		List<WornStack> worn = Rings.all(player, PylonCharger::chargeable);
		for (WornStack stack : worn) {
			double added = chargeOne(stack.stack(), energy, settings, ticks);
			if (added > 0) {
				stack.save();
				moved += added;
			}
		}
		return moved;
	}

	static boolean chargeable(ItemStack stack) {
		return stack.getItem() instanceof IAEItemPowerStorage power && power.getAEMaxPower(stack) > 0
				&& power.getPowerFlow(stack).isAllowInsertion();
	}

	private static double chargeOne(ItemStack stack, IEnergyService energy, PylonSettings settings, int ticks) {
		if (!chargeable(stack)) {
			return 0;
		}
		IAEItemPowerStorage power = (IAEItemPowerStorage) stack.getItem();
		double wanted = settings.charge(power.getAEMaxPower(stack) - power.getAECurrentPower(stack), ticks);
		if (wanted <= 0) {
			return 0;
		}
		// What the item can take, then only that much from the network. Energy Cells stack, and what
		// is saved on a stack counts for each item in it.
		int count = stack.getCount();
		double fits = wanted - power.injectAEPower(stack, wanted, Actionable.SIMULATE);
		double drawn = GridEnergy.draw(energy, fits * count, PowerMultiplier.ONE);
		if (drawn <= 0) {
			return 0;
		}
		power.injectAEPower(stack, drawn / count, Actionable.MODULATE);
		return drawn;
	}
}
