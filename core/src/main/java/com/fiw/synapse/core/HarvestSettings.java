package com.fiw.synapse.core;

/**
 * Server settings of the Harvesting Plane.
 *
 * @param ticksPerOperation ticks between two blocks with no Speed Card
 * @param energyPerBlock AE spent for one block with no cards
 * @param radiusPerRangeCard blocks each Range Card adds to the harvest area's radius
 * @param maxTreeLogs a bigger connected log structure is not felled at all
 * @param minTreeLeaves natural leaves that must touch the logs; 0 fells any logs
 * @param breakLeaves whether the Tree Feller also takes the natural leaves
 * @param dropRadius blocks around the harvest area in which the Tree Feller picks up what fell from the trees; 0 for none
 */
public record HarvestSettings(int ticksPerOperation, double energyPerBlock, int radiusPerRangeCard,
		int maxTreeLogs, int minTreeLeaves, boolean breakLeaves, int dropRadius) {
	public static final HarvestSettings DEFAULT = new HarvestSettings(40, 8.0, 1, 256, 4, true, 4);

	/** Ticks between two blocks: the base time divided by one plus the Speed Cards. */
	public int interval(int speedCards) {
		return Math.max(1, ticksPerOperation / (1 + Math.max(0, speedCards)));
	}

	/** AE for one block. Every card adds the base cost again. */
	public double energy(int speedCards, int rangeCards) {
		return energyPerBlock * (1 + Math.max(0, speedCards) + Math.max(0, rangeCards));
	}

	public int radius(int rangeCards) {
		return radiusPerRangeCard * Math.max(0, rangeCards);
	}
}
