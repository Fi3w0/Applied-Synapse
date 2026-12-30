package com.fiw.synapse.neoforge.clienttest;

import java.util.List;
import java.util.Set;

import com.fiw.synapse.client.DeviceMarker;
import com.fiw.synapse.client.integration.NetworkMapView;
import com.fiw.synapse.client.ring.RingView;
import com.fiw.synapse.client.scanner.ScannerOutlines;
import com.fiw.synapse.core.scanner.ProblemBox;
import com.fiw.synapse.core.scanner.ProblemKind;
import com.fiw.synapse.scanner.ScannerOutlinesPayload;

import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ServerLevelData;

/**
 * What the client remembers of a place ends with it: a trip to the Nether shows none of the
 * Overworld's outlines at the same coordinates, and the next world starts with nothing of the last.
 */
final class WorldChangeScenario implements ClientScenario {
	private static final BlockPos DEVICE = new BlockPos(2, 100, 0);

	@Override
	public String name() {
		return "world_change";
	}

	@Override
	public void run(TestClient test) {
		test.onServer(RingScenario::build);
		test.waitServer("the access point online", server -> RingScenario.accessPoint(server).isActive());
		test.onServer(RingScenario::equip);
		test.waitClient("the ring", () -> RingView.status().worn() && NetworkMapView.current().active());
		remember(test);
		test.check(test.client(() -> ScannerOutlines.shown().size() == 1 && DEVICE.equals(DeviceMarker.shown())),
				"nothing is outlined in the first place");

		travel(test, Level.NETHER);
		none(test, "in the Nether");

		// Back, since the next world starts in the Overworld too.
		travel(test, Level.OVERWORLD);
		remember(test);
		long time = test.client(() -> test.minecraft.level.getGameTime());
		TestWorld.leave(test);
		TestWorld.create(test);
		// An older world than the last one: its clock is no protection.
		test.onServer(server -> ((ServerLevelData) server.overworld().getLevelData()).setGameTime(time + 20));
		test.waitClient("the later clock", () -> test.minecraft.level.getGameTime() >= time + 20);
		none(test, "in the next world");
		test.client(() -> {
			test.check(!RingView.status().worn(), "the last world's ring is still worn");
			test.check(!NetworkMapView.current().active(), "the last world's network is still on the map");
		});
	}

	private static void travel(TestClient test, ResourceKey<Level> to) {
		test.onServer(server -> PartRig.player(server).teleportTo(server.getLevel(to), 2.5, 100, 4.5, Set.of(), 180.0F,
				10.0F, true));
		test.waitClient(to.identifier().toString(),
				() -> test.minecraft.level != null && test.minecraft.level.dimension() == to);
	}

	/** Both kinds of outline, for as long as they can last. */
	private static void remember(TestClient test) {
		test.client(() -> {
			ScannerOutlines.receive(new ScannerOutlinesPayload(100_000, List.of(ProblemBox.block(ProblemKind.UNLOADED,
					DEVICE.getX(), DEVICE.getY(), DEVICE.getZ()))));
			DeviceMarker.show("Device", GlobalPos.of(test.minecraft.level.dimension(), DEVICE));
		});
	}

	private static void none(TestClient test, String where) {
		test.client(() -> {
			boolean outlines = ScannerOutlines.shown().isEmpty();
			boolean device = DeviceMarker.shown() == null;
			test.check(outlines && device, "still outlined " + where + ":" + (outlines ? "" : " the scanner's problems")
					+ (device ? "" : " the picked device"));
		});
	}
}
