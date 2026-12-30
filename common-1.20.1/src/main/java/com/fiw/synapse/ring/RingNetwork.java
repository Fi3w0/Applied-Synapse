package com.fiw.synapse.ring;

import org.jetbrains.annotations.Nullable;

import com.fiw.synapse.core.Saturated;

import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

import appeng.api.networking.IGrid;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEKey;
import appeng.api.storage.MEStorage;
import appeng.api.storage.StorageHelper;

/**
 * A worn, online ring's access to its network. The network pays AE2's usual storage cost; the
 * ring's battery pays the card's own cost per item.
 */
public record RingNetwork(IGrid grid, Player player, WornStack ring) {
	/** The worn ring's network when the ring is linked, in range and has power and the player can act; else null. */
	@Nullable
	public static RingNetwork connect(Player player) {
		if (!canAct(player)) {
			return null;
		}
		WornStack worn = Rings.worn(player);
		if (worn == null) {
			return null;
		}
		RingLink link = RingLink.check(player, worn.stack());
		if (!link.online() || !hasPower(worn.stack())) {
			return null;
		}
		return new RingNetwork(link.grid(), player, worn);
	}

	/** Why {@link #connect} gives no network, for the player who pressed a ring key. */
	static Component whyNot(Player player) {
		WornStack worn = Rings.worn(player);
		if (worn == null) {
			return Component.translatable("ring.applied_synapse.not_worn");
		}
		RingStatus status = RingLink.check(player, worn.stack()).status();
		return Component.translatable("ring.applied_synapse.offline",
				(status == RingStatus.ONLINE ? RingStatus.NO_POWER : status).text());
	}

	/** Dead players (with keepInventory) and spectators still wear a ring, but its cards do nothing for them. */
	static boolean canAct(Player player) {
		return player.isAlive() && !player.isSpectator();
	}

	static boolean hasPower(ItemStack ring) {
		return ((MeRingItem) ring.getItem()).getAECurrentPower(ring) > 0;
	}

	public boolean active(RingCard card) {
		return MeRingItem.active(ring.stack(), card);
	}

	public MEStorage storage() {
		return grid.getStorageService().getInventory();
	}

	public long available(AEKey key) {
		return Saturated.wrapped(grid.getStorageService().getCachedInventory().get(key));
	}

	/** Takes up to {@code max} from the network, as many as the battery can pay for. */
	public long take(AEKey key, long max, double energyEach) {
		long amount = Math.min(max, affordable(energyEach));
		if (amount <= 0) {
			return 0;
		}
		long taken = com.fiw.synapse.Numbers.clamp(
				StorageHelper.poweredExtraction(grid.getEnergyService(), storage(), key, amount, source()),
				0, amount);
		MeRingItem.use(ring.stack(), taken * energyEach);
		return taken;
	}

	/** Puts up to {@code amount} into the network, as many as the battery can pay for. */
	public long give(AEKey key, long amount, double energyEach) {
		long allowed = Math.min(amount, affordable(energyEach));
		if (allowed <= 0) {
			return 0;
		}
		long given = com.fiw.synapse.Numbers.clamp(
				StorageHelper.poweredInsert(grid.getEnergyService(), storage(), key, allowed, source()),
				0, allowed);
		MeRingItem.use(ring.stack(), given * energyEach);
		return given;
	}

	private long affordable(double energyEach) {
		if (energyEach <= 0 || MeRingItem.creative(ring.stack())) {
			return Long.MAX_VALUE;
		}
		double power = ((MeRingItem) ring.stack().getItem()).getAECurrentPower(ring.stack());
		return (long) Math.floor(power / energyEach);
	}

	private IActionSource source() {
		return IActionSource.ofPlayer(player);
	}

	/** Saves the ring and lights its lines up for everyone who sees the player. */
	public void fired() {
		ring.save();
		RingContent.look.pulse(player);
	}
}
