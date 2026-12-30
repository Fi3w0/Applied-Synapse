package com.fiw.synapse.scanner;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

import com.fiw.synapse.core.StallTracker;
import com.fiw.synapse.core.scanner.DeviceMemory;
import com.fiw.synapse.core.scanner.HeldTimer;

import net.minecraft.core.GlobalPos;
import net.minecraft.network.chat.Component;

import appeng.api.networking.crafting.ICraftingCPU;
import appeng.api.stacks.AEKey;
import appeng.parts.AEBasePart;

/**
 * What the scanner keeps between scans of one network: where devices were (for the unloaded
 * check), how long providers, buses and crafting jobs have been stuck, and the broken
 * patterns of each provider until its patterns or the recipes change.
 */
final class NetworkRecord {
	final DeviceMemory<GlobalPos> devices = new DeviceMemory<>();
	final NodePlaces places = new NodePlaces();
	final HeldTimer<Devices.Device> blockedProviders = new HeldTimer<>();
	final HeldTimer<Devices.Device> waitingProviders = new HeldTimer<>();
	final HeldTimer<Devices.Device> stuckBuses = new HeldTimer<>();
	/** The last look at each import bus, and how many scans looked at some. */
	final Map<AEBasePart, BusChecks.ImportLook> imports = new WeakHashMap<>();
	long importScans;
	final StallTracker<ICraftingCPU, AEKey> jobs = new StallTracker<>();
	final Map<Devices.Device, PatternCheck> patterns = new HashMap<>();
	long lastScanTick = -1;
	ProblemCollector.Scan lastScan;

	/** Broken patterns of one provider, valid while its patterns and the recipe set are the same. */
	record PatternCheck(int contentHash, Object recipes, int total, int broken, List<Component> names) {
	}

	/** Ticks since the last scan, at least 1; the first scan counts as one scan interval. */
	long elapsed(long gameTime, int scanTicks) {
		long elapsed = lastScanTick < 0 ? scanTicks : Math.max(1, gameTime - lastScanTick);
		lastScanTick = gameTime;
		return elapsed;
	}
}
