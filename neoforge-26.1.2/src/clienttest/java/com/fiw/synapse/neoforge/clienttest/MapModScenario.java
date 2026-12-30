package com.fiw.synapse.neoforge.clienttest;

import java.util.List;
import java.util.Set;

import com.fiw.synapse.client.integration.NetworkMapView;
import com.fiw.synapse.client.ring.RingView;
import com.fiw.synapse.ring.MeRingItem;
import com.fiw.synapse.ring.RingContent;
import com.fiw.synapse.ring.RingStatus;
import com.fiw.synapse.ring.Waypoint;

import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;

import net.neoforged.fml.ModList;

/**
 * Next to FTB Chunks, JourneyMap or Xaero's Minimap: the ring's waypoints and the network's devices are on its map,
 * follow the ring, and leave the player's own waypoints alone.
 */
final class MapModScenario implements ClientScenario {
	/** Far enough apart that JourneyMap does not write one name over the other. */
	static final BlockPos FARM = new BlockPos(-26, 100, -14);
	static final BlockPos OWN = new BlockPos(26, 100, -12);

	/** What the scenario asks of one map mod. */
	interface MapMod {
		void addOwn(BlockPos pos, String name);

		/** Names of all waypoints on the map. */
		List<String> waypoints();

		/** Xaero's Minimap has no place for them. */
		default boolean showsDevices() {
			return true;
		}

		int deviceMarkers();

		void openMap();

		/** What else of ours should be on the minimap and is not, or an empty text. */
		default String missing() {
			return "";
		}
	}

	@Override
	public String name() {
		return "map_mod";
	}

	/** Needs {@code CLIENTTEST_ARGS=-Paddons=ftbchunks} or {@code journeymap} or {@code xaero}. */
	@Override
	public boolean inAll() {
		return false;
	}

	@Override
	public void run(TestClient test) {
		MapMod map = ModList.get().isLoaded("ftbchunks") ? new FtbMap()
				: ModList.get().isLoaded("journeymap") ? new JourneyMap()
				: ModList.get().isLoaded("xaerominimap") ? new XaeroMap() : null;
		test.check(map != null, "run with CLIENTTEST_ARGS=-Paddons=ftbchunks, journeymap or xaero");
		test.onServer(RingScenario::build);
		test.waitServer("the access point online", server -> RingScenario.accessPoint(server).isActive());
		test.waitTicks(100);
		test.client(() -> map.addOwn(OWN, "Mine"));
		test.onServer(RingScenario::equip);
		waypoints(test, new Waypoint("Farm", GlobalPos.of(Level.OVERWORLD, FARM)),
				new Waypoint("Same place", GlobalPos.of(Level.OVERWORLD, OWN)));
		test.waitClient("the ring online", () -> RingView.status().status() == RingStatus.ONLINE);
		test.waitClient("the network map", () -> !NetworkMapView.current().markers().isEmpty());
		waitFor(test, map, "Farm", true);
		waitFor(test, map, "Mine", true);
		test.waitClient("the drive and the station on the map", () -> !map.showsDevices() || map.deviceMarkers() >= 2);
		// Some way off, or the player's own icon covers the devices.
		test.onServer(server -> {
			server.overworld().setBlockAndUpdate(new BlockPos(0, 99, 11), Blocks.SMOOTH_STONE.defaultBlockState());
			PartRig.player(server).teleportTo(server.overworld(), 0.5, 100, 11.5, Set.of(), 180.0F, 10.0F, true);
		});
		test.waitTicks(60);
		test.screenshot("minimap");
		String missing = test.client(map::missing);
		test.check(missing.isEmpty(), missing);
		test.client(map::openMap);
		test.waitTicks(60);
		test.screenshot("map");
		test.client(() -> test.minecraft.setScreen(null));

		// Taken off the ring, they leave the map. The player's own stays.
		waypoints(test);
		waitFor(test, map, "Farm", false);
		waitFor(test, map, "Same place", false);
		test.waitTicks(40);
		test.check(test.client(map::waypoints).contains("Mine"),
				"the player's own waypoint is gone: " + test.client(map::waypoints));

		// Changed while the player is in another dimension, the old place does not come back.
		waypoints(test, new Waypoint("Farm", GlobalPos.of(Level.OVERWORLD, FARM)));
		waitFor(test, map, "Farm", true);
		travel(test, Level.NETHER);
		waypoints(test, new Waypoint("Mill", GlobalPos.of(Level.OVERWORLD, FARM.east(20))));
		test.waitClient("the change", () -> RingView.status().waypoints().getFirst().name().equals("Mill"));
		travel(test, Level.OVERWORLD);
		waitFor(test, map, "Mill", true);
		waitFor(test, map, "Farm", false);

		test.onServer(server -> RingContent.slot.set(PartRig.player(server), ItemStack.EMPTY));
		waitFor(test, map, "Mill", false);
		test.waitClient("no devices without the ring", () -> map.deviceMarkers() == 0);
	}

	private static void travel(TestClient test, ResourceKey<Level> to) {
		test.onServer(server -> {
			ServerLevel level = server.getLevel(to);
			level.setBlockAndUpdate(new BlockPos(0, 99, 11), Blocks.SMOOTH_STONE.defaultBlockState());
			PartRig.player(server).teleportTo(level, 0.5, 100, 11.5, Set.of(), 180.0F, 10.0F, true);
		});
		test.waitClient("the other dimension", () -> test.minecraft.level != null
				&& test.minecraft.level.dimension().equals(to) && test.minecraft.screen == null);
		test.waitTicks(40);
	}

	private static void waitFor(TestClient test, MapMod map, String name, boolean there) {
		test.waitClient(name + (there ? " on" : " off") + " the map", () -> map.waypoints().contains(name) == there);
	}

	private static void waypoints(TestClient test, Waypoint... waypoints) {
		test.onServer(server -> {
			ItemStack ring = RingScenario.worn(server).copy();
			MeRingItem.setWaypoints(ring, List.of(waypoints));
			RingContent.slot.set(PartRig.player(server), ring);
		});
	}
}
