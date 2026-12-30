package com.fiw.synapse.neoforge.gametest;

import static com.fiw.synapse.neoforge.gametest.StockKeeperTests.check;

import java.util.List;

import com.fiw.synapse.core.integration.IntrusionAlert;
import com.fiw.synapse.core.integration.NetworkMapMath;
import com.fiw.synapse.core.integration.NetworkMarkerKind;
import com.fiw.synapse.integration.NetworkMapCollector;
import com.fiw.synapse.integration.NetworkMapPayload;
import com.fiw.synapse.neoforge.integration.AddonAdapters;
import com.fiw.synapse.ring.RingContent;
import com.fiw.synapse.security.SecurityContent;
import com.fiw.synapse.security.SecurityStationBlockEntity;

import io.netty.buffer.Unpooled;

import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;

import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.network.connection.ConnectionType;

import appeng.api.ids.AEComponents;
import appeng.api.networking.IGrid;
import appeng.blockentity.storage.DriveBlockEntity;
import appeng.core.definitions.AEBlocks;
import appeng.core.definitions.AEItems;

/** Network map markers, problem counts, payload codec round-trip, and base intrusion alerts. */
final class IntegrationTests {
	private static final int BOOT_TICKS = 50;

	/** Collects drives, crafting CPUs, Security Station and problem devices; codec round-trips cleanly. */
	static void networkMapMarkersAndCodec(GameTestHelper helper) {
		FakePlayer owner = SecurityNetwork.player(helper, "Owner");
		helper.setBlock(new BlockPos(0, 1, 1), AEBlocks.CREATIVE_ENERGY_CELL.block());
		helper.setBlock(new BlockPos(1, 1, 1), AEBlocks.DRIVE.block());
		DriveBlockEntity.class.cast(helper.getBlockEntity(new BlockPos(1, 1, 1)))
				.getInternalInventory().setItemDirect(0, AEItems.ITEM_CELL_64K.stack());
		helper.setBlock(new BlockPos(2, 1, 1), AEBlocks.CRAFTING_STORAGE_64K.block());
		helper.setBlock(new BlockPos(3, 1, 1), SecurityContent.block.get());
		SecurityStationBlockEntity station = SecurityStationBlockEntity.class.cast(helper.getBlockEntity(new BlockPos(3, 1, 1)));
		station.placedBy(owner);
		helper.setBlock(new BlockPos(1, 2, 1), AEBlocks.WIRELESS_ACCESS_POINT.block());

		helper.startSequence()
				.thenIdle(BOOT_TICKS)
				.thenExecute(() -> {
					IGrid grid = station.node().getGrid();
					check(helper, grid != null && station.node().isActive(), "station not active");
					ItemStack ring = new ItemStack(RingContent.ring.get());
					ring.set(AEComponents.WIRELESS_LINK_TARGET,
							GlobalPos.of(helper.getLevel().dimension(), helper.absolutePos(new BlockPos(1, 2, 1))));
					BlockPos near = helper.absolutePos(new BlockPos(1, 1, 1));
					owner.setPos(near.getX(), near.getY(), near.getZ());

					NetworkMapPayload payload = NetworkMapCollector.collect(owner, grid, ring);
					check(helper, payload.active(), "payload not active");
					check(helper, hasKind(payload, NetworkMarkerKind.DRIVE), "missing drive marker: " + payload.markers());
					check(helper, hasKind(payload, NetworkMarkerKind.CRAFTING_CPU),
							"missing CPU marker: " + payload.markers());
					check(helper, hasKind(payload, NetworkMarkerKind.SECURITY_STATION),
							"missing station marker: " + payload.markers());
					check(helper, payload.problemCount() == 0, "unexpected problems: " + payload.problemCount());

					// Verify payload stream codec round-trip.
					RegistryFriendlyByteBuf buf = new RegistryFriendlyByteBuf(Unpooled.buffer(),
							helper.getLevel().registryAccess(), ConnectionType.NEOFORGE);
					NetworkMapPayload.STREAM_CODEC.encode(buf, payload);
					NetworkMapPayload decoded = NetworkMapPayload.STREAM_CODEC.decode(buf);
					check(helper, decoded.equals(payload), "codec mismatch: " + decoded);
				})
				.thenSucceed();
	}

	/** Guarded network flags nearby untrusted stranger, ignores trusted/owner/far/spectator and unguarded nets. */
	static void intrusionAlertAndNegatives(GameTestHelper helper) {
		FakePlayer owner = SecurityNetwork.player(helper, "Owner");
		FakePlayer trusted = SecurityNetwork.player(helper, "Friend");
		FakePlayer stranger = SecurityNetwork.player(helper, "Intruder");

		helper.setBlock(new BlockPos(0, 1, 1), AEBlocks.CREATIVE_ENERGY_CELL.block());
		helper.setBlock(new BlockPos(1, 1, 1), AEBlocks.DRIVE.block());
		BlockPos stationRel = new BlockPos(2, 1, 1);

		helper.startSequence()
				.thenIdle(BOOT_TICKS)
				.thenExecute(() -> {
					DriveBlockEntity drive = DriveBlockEntity.class.cast(helper.getBlockEntity(new BlockPos(1, 1, 1)));
					IGrid grid = drive.getMainNode().getGrid();
					check(helper, grid != null, "drive grid missing");
					BlockPos abs = helper.absolutePos(new BlockPos(1, 1, 1));
					List<NetworkMapMath.Pos3> points = List.of(new NetworkMapMath.Pos3(abs.getX(), abs.getY(), abs.getZ()));

					// Negative 1: unguarded network produces no intrusion alert even when stranger stands next to it.
					stranger.setPos(abs.getX() + 2, abs.getY(), abs.getZ());
					check(helper, NetworkMapCollector.detectIntrusion(List.of(stranger), grid, points) == null,
							"unguarded network raised intrusion alert");

					// Place Security Station owned by Owner with Friend trusted.
					helper.setBlock(stationRel, SecurityContent.block.get());
					SecurityStationBlockEntity station = SecurityStationBlockEntity.class.cast(helper.getBlockEntity(stationRel));
					station.placedBy(owner);
					station.addTrusted(trusted.getUUID(), "Friend");
				})
				.thenIdle(BOOT_TICKS)
				.thenExecute(() -> {
					SecurityStationBlockEntity station = SecurityStationBlockEntity.class.cast(helper.getBlockEntity(stationRel));
					IGrid grid = station.node().getGrid();
					check(helper, grid != null, "station grid missing");
					BlockPos abs = helper.absolutePos(stationRel);
					List<NetworkMapMath.Pos3> points = List.of(new NetworkMapMath.Pos3(abs.getX(), abs.getY(), abs.getZ()));

					// Negative 2: owner and trusted player right next to the network do not trigger alerts.
					owner.setPos(abs.getX() + 1, abs.getY(), abs.getZ());
					trusted.setPos(abs.getX() + 2, abs.getY(), abs.getZ());
					check(helper, NetworkMapCollector.detectIntrusion(List.of(owner, trusted), grid, points) == null,
							"trusted player triggered intrusion alert");

					// Negative 3: stranger outside range (50 blocks away > 24 default) does not trigger.
					stranger.setPos(abs.getX() + 50, abs.getY(), abs.getZ());
					check(helper, NetworkMapCollector.detectIntrusion(List.of(stranger), grid, points) == null,
							"out-of-range stranger triggered intrusion alert");

					// Positive: stranger within 24 blocks triggers alert with their name and coordinates.
					stranger.setPos(abs.getX() + 6, abs.getY(), abs.getZ());
					IntrusionAlert alert = NetworkMapCollector.detectIntrusion(List.of(owner, trusted, stranger),
							grid, points);
					check(helper, alert != null && "Intruder".equals(alert.intruderName()),
							"stranger inside range did not trigger alert: " + alert);

					// Negative 4: spectator stranger is ignored.
					stranger.setGameMode(GameType.SPECTATOR);
					check(helper, NetworkMapCollector.detectIntrusion(List.of(stranger), grid, points) == null,
							"spectator triggered intrusion alert");
				})
				.thenSucceed();
	}

	private static boolean hasKind(NetworkMapPayload payload, NetworkMarkerKind kind) {
		return payload.markers().stream().anyMatch(m -> m.kind() == kind);
	}

	/** An adapter whose add-on changed is asked once, and the game goes on without it. */
	static void changedAddonTurnsOffItsAdapter(GameTestHelper helper) {
		int[] asked = new int[1];
		var adapter = AddonAdapters.<String, String>orElse(name -> {
			asked[0]++;
			throw new NoSuchMethodError("moved");
		}, name -> "without " + name);
		helper.assertTrue(adapter.apply("a").equals("without a") && adapter.apply("b").equals("without b"),
				"wrong answer");
		helper.assertTrue(asked[0] == 1, "asked " + asked[0] + " times");
		helper.assertTrue(AddonAdapters.<String, String>orElse(name -> name, name -> "").apply("c").equals("c"),
				"a working adapter is not used");
		helper.succeed();
	}

	private IntegrationTests() {
	}
}
