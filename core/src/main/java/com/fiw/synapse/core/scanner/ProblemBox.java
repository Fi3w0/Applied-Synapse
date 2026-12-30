package com.fiw.synapse.core.scanner;

/**
 * One problem the scanner outlines: its kind and the blocks it covers, from the low corner to
 * the high corner inclusive (one block for a device, the whole cluster for a crafting CPU).
 */
public record ProblemBox(ProblemKind kind, int minX, int minY, int minZ, int maxX, int maxY, int maxZ) {
	public ProblemBox {
		if (minX > maxX || minY > maxY || minZ > maxZ) {
			throw new IllegalArgumentException("box corners out of order");
		}
	}

	public static ProblemBox block(ProblemKind kind, int x, int y, int z) {
		return new ProblemBox(kind, x, y, z, x, y, z);
	}

	/** Whether the block at this place is one the box covers. */
	public boolean contains(int x, int y, int z) {
		return x >= minX && x <= maxX && y >= minY && y <= maxY && z >= minZ && z <= maxZ;
	}

	/** Squared distance from a point to the nearest edge of the box; 0 inside it. */
	public double distanceSq(double x, double y, double z) {
		double dx = gap(x, minX, maxX + 1);
		double dy = gap(y, minY, maxY + 1);
		double dz = gap(z, minZ, maxZ + 1);
		return dx * dx + dy * dy + dz * dz;
	}

	private static double gap(double v, double low, double high) {
		return v < low ? low - v : v > high ? v - high : 0;
	}
}
