package com.fiw.synapse.clienttest;

import java.util.List;

import com.fiw.synapse.anchor.AnchorContent;
import com.fiw.synapse.client.integration.MapPoint;
import com.fiw.synapse.client.integration.NetworkMapView;
import com.fiw.synapse.client.ring.RingView;
import com.fiw.synapse.core.integration.IntrusionAlert;
import com.fiw.synapse.integration.NetworkMapPayload;
import com.fiw.synapse.ring.MeRingItem;
import com.fiw.synapse.ring.RingContent;
import com.fiw.synapse.ring.RingStatus;
import com.fiw.synapse.ring.Waypoint;

import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

import org.lwjgl.glfw.GLFW;

/**
 * What the ring draws in the world: the beacon of a waypoint, of a team mark set with its key and
 * of an intruder, with their names on the compass. Then the Anchor Checker's answer in the chat.
 */
final class WorldMarksScenario implements ClientScenario {
	@Override
	public String name() {
		return "world_marks";
	}

	@Override
	public void run(TestClient test) {
		test.onServer(RingScenario::build);
		test.waitServer("the access point online", server -> RingScenario.accessPoint(server).isActive());
		test.onServer(RingScenario::equip);
		test.onServer(server -> {
			ItemStack ring = RingScenario.worn(server);
			MeRingItem.setWaypoints(ring, List.of(new Waypoint("Granja de hierro",
					GlobalPos.of(Level.OVERWORLD, new BlockPos(-6, 100, -14)))));
			RingContent.slot.set(PartRig.player(server), ring);
		});
		test.waitClient("the waypoint", () -> RingView.status().status() == RingStatus.ONLINE
				&& RingView.status().waypoints().size() == 1);
		test.waitClient("the end of the start", () -> RingView.bootElapsed() < 0);
		test.input.key(GLFW.GLFW_KEY_COMMA);
		test.waitClient("the team mark", () -> RingView.status().marks().size() == 1);
		test.waitTicks(80);
		// Alone in this world, so the intruder comes from here; the server's next map clears it.
		test.client(() -> NetworkMapView.receive(new NetworkMapPayload(true, Level.OVERWORLD, List.of(),
				new IntrusionAlert("ANameOf16Letters", 7, 100, -14), 0)));
		test.screenshot("beacons");
		int red = ScannerScenario.redPixels(test, "world_marks-beacons", 0.63, 0.31, 0.70, 0.38);
		test.check(red >= 40, "the intruder's beam is not over its place, red pixels " + red);
		test.client(() -> {
			NetworkMapView.clear();
			int marks = MapPoint.current().size();
			test.check(marks == 2, marks + " places without an intruder");
			test.check(MapPoint.current() == MapPoint.current(), "the places are listed anew for each frame");
			NetworkMapView.receive(new NetworkMapPayload(true, Level.OVERWORLD, List.of(),
					new IntrusionAlert("Intruder", 7, 100, -14), 0));
			test.check(MapPoint.current().size() == 3, "a new intruder is not among the places");
		});

		test.onServer(server -> PartRig.player(server).getInventory().setItem(0,
				new ItemStack(AnchorContent.anchorChecker.get())));
		test.waitClient("the checker in hand",
				() -> test.minecraft.player.getMainHandItem().is(AnchorContent.anchorChecker.get()));
		test.input.click(TestInput.RIGHT);
		test.waitTicks(10);
		test.screenshot("anchor_checker");
	}
}
