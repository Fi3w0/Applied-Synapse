package com.fiw.synapse.client.ring;

import com.fiw.synapse.client.integration.NetworkMapView;
import com.fiw.synapse.ring.AimPayload;
import com.fiw.synapse.ring.RingStatus;
import com.fiw.synapse.ring.RingStatusPayload;

import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.Holder;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Util;

/** The client's copy of the worn ring's state, from the last status packet. */
public final class RingView {
	/** How long the boot sequence shows, in milliseconds. */
	public static final long BOOT_MILLIS = 2600;
	/** When the boot sequence turns from "linking" to the result. */
	public static final long LINKED_AT = 1400;

	private static RingStatusPayload status = RingStatusPayload.REMOVED;
	private static AimPayload aim = AimPayload.NOTHING;
	private static long bootStarted = Long.MIN_VALUE;
	private static boolean chirped = true;

	private RingView() {
	}

	public static RingStatusPayload status() {
		return status;
	}

	public static AimPayload aim() {
		return aim;
	}

	public static void receive(AimPayload payload) {
		aim = payload;
	}

	public static void receive(RingStatusPayload payload) {
		boolean mapChanged = payload.worn() != status.worn() || !payload.waypoints().equals(status.waypoints())
				|| !payload.marks().equals(status.marks());
		status = payload;
		if (!payload.worn()) {
			aim = AimPayload.NOTHING;
		}
		if (payload.boot()) {
			bootStarted = Util.getMillis();
			chirped = false;
			chirp(1.2F);
		}
		// Energy changes every second; only waypoints and marks are worth drawing the maps again.
		if (mapChanged) {
			NetworkMapView.notifyListeners();
		}
	}

	/** Milliseconds since the boot sequence started, or -1 when none is showing. */
	public static long bootElapsed() {
		long elapsed = Util.getMillis() - bootStarted;
		if (bootStarted == Long.MIN_VALUE || elapsed > BOOT_MILLIS) {
			return -1;
		}
		if (!chirped && elapsed >= LINKED_AT) {
			chirped = true;
			chirp(status.status() == RingStatus.ONLINE ? 1.8F : 0.8F);
		}
		return elapsed;
	}

	/** The soft chirp of the boot sequence: a high or, when offline, a low chime. */
	private static void chirp(float pitch) {
		Minecraft.getInstance().getSoundManager()
				.play(SimpleSoundInstance.forUI(Holder.direct(SoundEvents.AMETHYST_BLOCK_CHIME), pitch, 0.6F));
	}

	/** Back to no ring, for a new world. */
	public static void clear() {
		status = RingStatusPayload.REMOVED;
		aim = AimPayload.NOTHING;
		bootStarted = Long.MIN_VALUE;
		chirped = true;
		NetworkMapView.clear();
	}
}
