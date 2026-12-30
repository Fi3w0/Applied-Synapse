package com.fiw.synapse.core.integration;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Pure selection and range math for network map markers and base intrusion alerts. */
public final class NetworkMapMath {
	public static final int MAX_MARKERS = 128;

	public record Pos3(int x, int y, int z) {
	}

	public record Candidate(String name, double x, double y, double z) {
	}

	private NetworkMapMath() {
	}

	/**
	 * Deduplicates markers sharing the same block position (higher priority kind wins, so
	 * {@link NetworkMarkerKind#PROBLEM} always overrides a drive or CPU), sorts nearest to
	 * {@code (originX, originZ)}, and caps at {@code max}.
	 */
	public static List<NetworkMarker> dedupeAndCap(List<NetworkMarker> raw, int originX, int originZ, int max) {
		if (raw.isEmpty() || max <= 0) {
			return List.of();
		}
		Map<Pos3, NetworkMarker> byPos = new LinkedHashMap<>();
		for (NetworkMarker marker : raw) {
			Pos3 pos = new Pos3(marker.x(), marker.y(), marker.z());
			NetworkMarker existing = byPos.get(pos);
			if (existing == null || marker.kind().priority() > existing.kind().priority()) {
				byPos.put(pos, marker);
			}
		}
		List<NetworkMarker> out = new ArrayList<>(byPos.values());
		out.sort(Comparator.comparingLong(m -> dist2(m.x(), m.z(), originX, originZ)));
		return out.size() > max ? List.copyOf(out.subList(0, max)) : List.copyOf(out);
	}

	/**
	 * Finds the untrusted candidate closest to any network block within {@code range} blocks
	 * (inclusive). Returns null when range <= 0, no network points exist, or nobody is in range.
	 */
	public static IntrusionAlert nearestIntruder(List<Candidate> candidates, List<Pos3> networkPoints, int range) {
		if (range <= 0 || candidates.isEmpty() || networkPoints.isEmpty()) {
			return null;
		}
		int minX = Integer.MAX_VALUE;
		int minY = Integer.MAX_VALUE;
		int minZ = Integer.MAX_VALUE;
		int maxX = Integer.MIN_VALUE;
		int maxY = Integer.MIN_VALUE;
		int maxZ = Integer.MIN_VALUE;
		for (Pos3 p : networkPoints) {
			if (p.x() < minX) minX = p.x();
			if (p.y() < minY) minY = p.y();
			if (p.z() < minZ) minZ = p.z();
			if (p.x() > maxX) maxX = p.x();
			if (p.y() > maxY) maxY = p.y();
			if (p.z() > maxZ) maxZ = p.z();
		}
		double limitSq = (double) range * range;
		Candidate best = null;
		double bestSq = Double.MAX_VALUE;
		for (Candidate c : candidates) {
			if (c.x() < minX - range || c.x() > maxX + range + 1
					|| c.y() < minY - range || c.y() > maxY + range + 1
					|| c.z() < minZ - range || c.z() > maxZ + range + 1) {
				continue;
			}
			for (Pos3 p : networkPoints) {
				double dx = c.x() - (p.x() + 0.5);
				double dy = c.y() - (p.y() + 0.5);
				double dz = c.z() - (p.z() + 0.5);
				double d2 = dx * dx + dy * dy + dz * dz;
				if (d2 <= limitSq && d2 < bestSq) {
					bestSq = d2;
					best = c;
				}
			}
		}
		return best == null ? null
				: new IntrusionAlert(best.name(), (int) Math.floor(best.x()), (int) Math.floor(best.y()),
						(int) Math.floor(best.z()));
	}

	private static long dist2(int x1, int z1, int x2, int z2) {
		long dx = (long) x1 - x2;
		long dz = (long) z1 - z2;
		return dx * dx + dz * dz;
	}
}
