package com.fiw.synapse.clienttest;

import com.fiw.synapse.gametest.TestCompat;
import com.fiw.synapse.client.hud.HudEvents;
import com.fiw.synapse.client.ring.RingView;
import com.fiw.synapse.ring.MeRingItem;
import com.fiw.synapse.ring.RingActionPayload;
import com.fiw.synapse.ring.RingContent;
import com.fiw.synapse.ring.RingStatus;

import net.minecraft.network.chat.Component;

/** A ring without the ME HUD card still says that a waypoint was saved, as the guide promises. */
final class RingWithoutHudCardScenario implements ClientScenario {
	@Override
	public String name() {
		return "ring_without_hud_card";
	}

	@Override
	public void run(TestClient test) {
		test.onServer(RingScenario::build);
		test.waitServer("the access point online", server -> RingScenario.accessPoint(server).isActive());
		test.onServer(server -> {
			RingScenario.equip(server);
			var ring = RingScenario.worn(server);
			TestCompat.clear(MeRingItem.cards(ring));
			RingContent.slot.set(PartRig.player(server), ring);
		});
		test.waitClient("the ring online without the card", () -> RingView.status().status() == RingStatus.ONLINE
				&& RingView.status().network() == null && RingView.bootElapsed() < 0);
		test.waitClient("no popup left", () -> HudEvents.showing() == null);
		test.onServer(server -> new RingActionPayload(RingActionPayload.Action.ADD_WAYPOINT, 0, "Home")
				.apply(PartRig.player(server)));
		test.waitClient("the waypoint on the client", () -> RingView.status().waypoints().size() == 1);
		test.waitTicks(5);
		test.check(test.client(() -> Component.translatable("hud.applied_synapse.notice.waypoint")
				.equals(HudEvents.showing())), "saving a waypoint shows no popup without the ME HUD card");
		test.screenshot("waypoint_saved");
	}
}
