package com.fiw.synapse.grid;

import appeng.api.networking.IManagedGridNode;

/** Asks AE2 to tick a device again. Both do nothing while it is on no network. */
public final class Ticking {
	private Ticking() {
	}

	/** Ends its sleep: it ticks at its own pace from now on. */
	public static void wake(IManagedGridNode device) {
		device.ifPresent((grid, node) -> grid.getTickManager().wakeDevice(node));
	}

	/** Has it ticked right away, asleep or not. */
	public static void alert(IManagedGridNode device) {
		device.ifPresent((grid, node) -> grid.getTickManager().alertDevice(node));
	}
}
