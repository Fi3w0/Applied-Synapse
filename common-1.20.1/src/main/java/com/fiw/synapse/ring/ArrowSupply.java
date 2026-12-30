package com.fiw.synapse.ring;

import com.fiw.synapse.codec.KeyStacks;
import java.util.function.Predicate;

import org.jetbrains.annotations.Nullable;

import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ProjectileWeaponItem;

import appeng.api.stacks.AEItemKey;

/**
 * Arrow supply card: when a bow or crossbow finds no arrows, one arrow moves from the network
 * into the inventory and the weapon uses it. Plain arrows first, then spectral, then tipped
 * ones if the ring allows them.
 */
public final class ArrowSupply {
	private ArrowSupply() {
	}

	/** The inventory stack the weapon should use, or empty when the card cannot help. */
	public static ItemStack supply(Player player, ItemStack weapon) {
		if (player.level().isClientSide() || !(weapon.getItem() instanceof ProjectileWeaponItem shooter)) {
			return ItemStack.EMPTY;
		}
		RingNetwork network = RingNetwork.connect(player);
		if (network == null || !network.active(RingCard.ARROW_SUPPLY)) {
			return ItemStack.EMPTY;
		}
		AEItemKey key = take(network, shooter.getAllSupportedProjectiles());
		if (key == null) {
			return ItemStack.EMPTY;
		}
		ItemStack arrow = key.toStack(1);
		if (!player.getInventory().add(arrow)) {
			Leftovers.store(network, arrow);
			return ItemStack.EMPTY;
		}
		network.fired();
		return find(player, key);
	}

	/** Takes one arrow that the weapon shoots; the network may list a kind it cannot give. */
	@Nullable
	private static AEItemKey take(RingNetwork network, Predicate<ItemStack> ammo) {
		for (AEItemKey key : new AEItemKey[] { AEItemKey.of(Items.ARROW), AEItemKey.of(Items.SPECTRAL_ARROW) }) {
			if (network.available(key) > 0 && take(network, key, ammo)) {
				return key;
			}
		}
		if (MeRingItem.options(network.ring().stack()).tippedArrows()) {
			for (AEItemKey tipped : RingSupply.scan(network, true).tippedKinds()) {
				if (take(network, tipped, ammo)) {
					return tipped;
				}
			}
		}
		return null;
	}

	private static boolean take(RingNetwork network, AEItemKey key, Predicate<ItemStack> ammo) {
		return ammo.test(KeyStacks.of(key))
				&& network.take(key, 1, RingContent.settings.get().energyPerItem()) == 1;
	}

	private static ItemStack find(Player player, AEItemKey key) {
		var inventory = player.getInventory();
		for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
			if (key.matches(inventory.getItem(slot))) {
				return inventory.getItem(slot);
			}
		}
		return ItemStack.EMPTY;
	}
}
