package com.fiw.synapse.core.ring;

/**
 * Server settings of the ME Ring and its cards. Energy is in AE.
 *
 * @param battery AE the ring holds with no energy cards
 * @param densePerCard battery multiples each Dense Energy Card adds (AE2's Energy Card adds 1)
 * @param singularityPerCard battery multiples a Singularity Energy Card adds
 * @param idlePerCard AE per tick for each active function card while the ring is linked and in range
 * @param energyPerItem AE for each item a card moves between ME and the player
 * @param totemEnergy AE for one Totem backup
 * @param totemCooldown ticks between two Totem backups
 * @param feedBelow the Auto-feed card eats when the food level is at or below this
 * @param rocketsKept the Rocket supply card tops the offhand up to this many rockets
 * @param rechargePerTick AE per tick the Recharge card moves from the network into the ring, and as much into the terminal inside
 * @param signalPerTick AE per tick while only the Signal Card keeps the ring online
 * @param markLifetime ticks a team mark stays visible
 */
public record RingSettings(double battery, int densePerCard, int singularityPerCard, double idlePerCard,
		double energyPerItem, double totemEnergy, int totemCooldown, int feedBelow, int rocketsKept, double rechargePerTick,
		double signalPerTick, int markLifetime) {
	public static final RingSettings DEFAULT = new RingSettings(200_000, 8, 64, 1.0, 10.0, 1_000, 6_000, 14,
			16, 40.0, 10.0, 6_000);

	/** Ticks between two ring updates on the server. Costs are charged per update. */
	public static final int UPDATE_TICKS = 20;

	/** Battery multiplier with the given energy cards, as AE2 counts them (at least 1). */
	public int batteryMultiplier(int energyCards, int denseCards, int singularityCards) {
		return 1 + Math.max(0, energyCards) + Math.max(0, denseCards) * densePerCard
				+ Math.max(0, singularityCards) * singularityPerCard;
	}

	/** AE one update costs more while only the Signal Card reaches the network. */
	public double signalCost() {
		return signalPerTick * UPDATE_TICKS;
	}

	/** AE one update costs with the given number of active function cards. */
	public double idleCost(int activeCards) {
		return idlePerCard * Math.max(0, activeCards) * UPDATE_TICKS;
	}
}
