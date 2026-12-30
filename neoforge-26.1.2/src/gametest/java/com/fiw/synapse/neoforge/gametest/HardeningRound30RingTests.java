package com.fiw.synapse.neoforge.gametest;

import static com.fiw.synapse.neoforge.gametest.StockKeeperTests.check;

import java.util.ArrayList;
import java.util.List;

import com.fiw.synapse.integration.NetworkMapPayload;
import com.fiw.synapse.ring.MeRingItem;
import com.fiw.synapse.ring.RingCard;
import com.fiw.synapse.ring.RingContent;
import com.fiw.synapse.ring.RingService;
import com.fiw.synapse.ring.RingStatusPayload;
import com.fiw.synapse.ring.Waypoint;

import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.common.ClientboundCustomPayloadPacket;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/** Hardening round 30: a ring with nothing new to say sends nothing. */
final class HardeningRound30RingTests {
	/** A ring whose state did not change sends nothing; a new waypoint, a setting and taking it off are sent. */
	static void sendsOnlyChanges(GameTestHelper helper) {
		RingRig rig = RingRig.build(helper);
		helper.startSequence().thenIdle(RingRig.BOOT_TICKS).thenExecute(() -> {
			ServerPlayer player = SecurityNetwork.player(helper, "RingPackets");
			BlockPos at = helper.absolutePos(new BlockPos(3, 1, 3));
			player.setPos(at.getX() + 0.5, at.getY(), at.getZ() + 0.5);
			var usual = player.connection;
			List<CustomPacketPayload> sent = listen(helper, player);
			ItemStack ring = rig.ring(RingRig.card(RingCard.HUD), RingContent.creativeEnergyCard.get());
			RingContent.slot.set(player, ring);

			RingService.update(player);
			check(helper, count(sent, RingStatusPayload.class) == 1 && count(sent, NetworkMapPayload.class) == 1,
					"putting the ring on sent " + sent);
			RingService.update(player);
			sent.clear();
			RingService.update(player);
			check(helper, sent.isEmpty(), "nothing changed, but sent " + sent);

			MeRingItem.setWaypoints(RingRig.worn(player),
					List.of(new Waypoint("home", GlobalPos.of(helper.getLevel().dimension(), at))));
			RingService.update(player);
			check(helper, count(sent, RingStatusPayload.class) == 1, "the new waypoint was not sent");
			sent.clear();
			RingService.refresh(player);
			check(helper, count(sent, RingStatusPayload.class) == 1, "a changed setting got no answer");

			// An unlinked ring says the same in every dimension, but map mods start a new map there.
			RingContent.slot.set(player, new ItemStack(RingContent.ring.get()));
			RingService.update(player);
			sent.clear();
			player.setServerLevel(helper.getLevel().getServer().getLevel(Level.NETHER));
			RingService.update(player);
			player.setServerLevel(helper.getLevel());
			check(helper, count(sent, RingStatusPayload.class) == 1 && count(sent, NetworkMapPayload.class) == 1,
					"a new dimension was sent " + sent);
			sent.clear();
			RingContent.slot.set(player, ItemStack.EMPTY);
			RingService.update(player);
			check(helper, sent.contains(RingStatusPayload.REMOVED), "taking the ring off was not sent");
			RingService.forget(player);
			player.connection = usual;
		}).thenSucceed();
	}

	private static long count(List<CustomPacketPayload> sent, Class<?> type) {
		return sent.stream().filter(type::isInstance).count();
	}

	private static List<CustomPacketPayload> listen(GameTestHelper helper, ServerPlayer player) {
		List<CustomPacketPayload> sent = new ArrayList<>();
		Connection connection = TestConnections.open();
		player.connection = new ServerGamePacketListenerImpl(helper.getLevel().getServer(), connection, player,
				CommonListenerCookie.createInitial(player.getGameProfile(), false)) {
			@Override
			public void send(Packet<?> packet) {
				if (packet instanceof ClientboundCustomPayloadPacket custom) {
					sent.add(custom.payload());
				}
			}
		};
		return sent;
	}

	private HardeningRound30RingTests() {
	}
}
