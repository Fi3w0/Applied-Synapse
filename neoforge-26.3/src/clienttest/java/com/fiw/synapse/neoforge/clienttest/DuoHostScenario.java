package com.fiw.synapse.neoforge.clienttest;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.InetAddress;
import java.util.Set;

import com.fiw.synapse.bus.RuleBusHost;
import com.fiw.synapse.card.CardContent;
import com.fiw.synapse.client.StockKeeperScreen;
import com.fiw.synapse.client.ring.RingView;
import com.fiw.synapse.client.security.StationScreen;
import com.fiw.synapse.emitter.EmitterContent;
import com.fiw.synapse.neoforge.ring.RingAttachments;
import com.fiw.synapse.ring.MeRingItem;
import com.fiw.synapse.ring.RingCard;
import com.fiw.synapse.ring.RingContent;
import com.fiw.synapse.security.SecurityContent;
import com.fiw.synapse.security.SecurityStationBlockEntity;
import com.fiw.synapse.stock.StockContent;
import com.fiw.synapse.stock.StockKeeperBlockEntity;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

import com.mojang.blaze3d.platform.InputConstants;

import appeng.api.config.Actionable;
import appeng.api.features.GridLinkables;
import appeng.api.stacks.AEItemKey;
import appeng.core.definitions.AEBlocks;

/**
 * The owner's half of two real players in one world (see {@code scripts/clienttest-duo}): opens the world to the
 * other client, shares each screen with it, then trusts it, locks it out and takes a machine away under both.
 * This client has the server, so it also sets the scene and reads what really happened.
 */
final class DuoHostScenario implements ClientScenario {
	static final String ADDRESS = "127.0.0.1";
	private static final BlockPos STATION = PartRig.CABLE.east();
	private static final BlockPos ACCESS_POINT = PartRig.CABLE.west(2).above();

	private final boolean rights;

	/** @param rights what each may do and see; else the numbers on shared screens */
	DuoHostScenario(boolean rights) {
		this.rights = rights;
	}

	@Override
	public String name() {
		return rights ? "duo_rights_host" : "duo_numbers_host";
	}

	@Override
	public boolean inAll() {
		return false;
	}

	@Override
	public void run(TestClient test) {
		Meeting meeting = new Meeting(test);
		meeting.run(() -> play(test, meeting));
	}

	private void play(TestClient test, Meeting meeting) {
		test.onServer(server -> {
			PartRig.build(server, EmitterContent.item);
			server.overworld().setBlockAndUpdate(ACCESS_POINT, AEBlocks.WIRELESS_ACCESS_POINT.block().defaultBlockState()
					.setValue(BlockStateProperties.FACING, Direction.UP));
			// Worn before the other one comes, who has to be told about it on joining.
			RingContent.slot.set(PartRig.player(server), ring(server));
			open(server);
		});
		meeting.done("world open");
		meeting.await("joined");
		test.onServer(server -> {
			test.check(!guest(server).getUUID().equals(PartRig.player(server).getUUID()), "both are the same player");
			server.getPlayerList().op(guest(server).nameAndId());
		});
		if (rights) {
			rings(test, meeting);
			trust(test, meeting);
			machineGone(test, meeting);
		} else {
			numbers(test, meeting);
		}
	}

	/** Each sets a number in every screen, and sees the other's. */
	private static void numbers(TestClient test, Meeting meeting) {
		for (DuoNumbers device : DuoNumbers.ALL) {
			PartRig.swap(test, device.part());
			test.onServer(server -> {
				if (PartRig.part(server) instanceof RuleBusHost bus) {
					bus.getUpgrades().addItems(new ItemStack(CardContent.regulator.get()));
				}
				standGuest(server);
			});
			test.waitTicks(20);
			meeting.done(device.name() + " there");
			device.enter(test);
			meeting.await(device.name() + " open");
			device.set(test, "45");
			meeting.await(device.name() + " seen");
			device.sees(test, meeting, "31");
			test.screenshot(device.name());
			ScreenChecks.close(test);
			meeting.await(device.name() + " closed");
		}
	}

	/** Each sees the other's ring and marks. */
	private static void rings(TestClient test, Meeting meeting) {
		test.onServer(DuoHostScenario::standGuest);
		test.check(!test.client(() -> wearsRing(test)), "the guest wears a ring before getting one");
		test.onServer(server -> RingContent.slot.set(guest(server), ring(server)));
		test.waitClient("the guest's ring on this client", () -> wearsRing(test));
		test.waitClient("a ring that is online", () -> RingView.status().network() != null);
		meeting.await("ring online");
		test.input.key(InputConstants.KEY_COMMA);
		meeting.await("mark seen");
		test.waitClient("the guest's mark and the own one", () -> RingView.status().marks().size() == 2);
	}

	/** A stranger gets nowhere; trusted, in; locked out, the open screen closes. */
	private static void trust(TestClient test, Meeting meeting) {
		PartRig.swap(test, EmitterContent.item);
		test.onServer(server -> {
			server.getPlayerList().deop(guest(server).nameAndId());
			server.overworld().setBlockAndUpdate(STATION, SecurityContent.block.get().defaultBlockState());
			station(server).placedBy(PartRig.player(server));
			standGuest(server);
		});
		test.waitTicks(20);
		meeting.done("guarded");
		meeting.await("refused");
		test.onServer(server -> test.check(guest(server).containerMenu == guest(server).inventoryMenu,
				"a stranger has a screen open on the server"));

		faceStation(test);
		ScreenChecks.openByUse(test, StationScreen.class);
		test.waitClient("the guest under ONLINE", () -> station(test).getMenu().view().online().size() == 1);
		test.screenshot("station_online");
		ScreenChecks.clickPanel(test, 60, 133);
		test.waitServer("the guest trusted", server -> station(server).trust().isTrusted(guest(server).getUUID()));
		test.waitClient("the guest under TRUSTED", () -> station(test).getMenu().view().trusted().size() == 1);
		meeting.done("trusted");
		meeting.await("let in");
		ScreenChecks.press(test, "gui.applied_synapse.security_station.lockdown_on");
		test.waitServer("the network locked", server -> station(server).isLockdown());
		meeting.await("locked out");
		ScreenChecks.press(test, "gui.applied_synapse.security_station.lockdown_off");
		test.waitServer("the network open", server -> !station(server).isLockdown());
		meeting.done("lifted");
		meeting.await("let in again");
		// The cross of the first trusted name.
		ScreenChecks.clickPanel(test, 161, 67);
		meeting.await("not trusted any more");
		ScreenChecks.close(test);
	}

	/** Both have the same Stock Keeper open when it goes. */
	private static void machineGone(TestClient test, Meeting meeting) {
		test.onServer(server -> {
			server.overworld().setBlockAndUpdate(STATION, Blocks.AIR.defaultBlockState());
			server.overworld().setBlockAndUpdate(PartRig.CABLE, StockContent.block.get().defaultBlockState());
			keeper(server).setRuleKey(0, AEItemKey.of(Items.IRON_INGOT));
			PartRig.lookAt(server, 30.0F);
			standGuest(server);
		});
		test.waitTicks(20);
		meeting.done("keeper there");
		ScreenChecks.openByUse(test, StockKeeperScreen.class);
		meeting.await("keeper open");
		PartScreenScenario.type(test, 0, "45");
		meeting.await("keeper seen");
		test.waitClient("the maximum the guest set", () -> ScreenChecks.fields(test).get(1).getValue().equals("31"));
		// Half typed when the block goes: it has nowhere to go to, and must not break anything.
		PartScreenScenario.fill(test, 0, "77");
		meeting.await("half typed");
		test.onServer(server -> server.overworld().destroyBlock(PartRig.CABLE, false));
		test.waitClient("the screen to close", () -> test.minecraft.gui.screen() == null);
		meeting.await("keeper closed");
		meeting.await("left");
		test.waitServer("the guest gone", server -> server.getPlayerList().getPlayers().size() == 1);
	}

	/** Only for this machine, and without asking Mojang who joins: the guest has no account. */
	private static void open(MinecraftServer server) {
		server.setUsesAuthentication(false);
		try {
			server.getConnection().startTcpServerListener(InetAddress.getByName(ADDRESS),
					Integer.getInteger("applied_synapse.clienttest.port"));
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}
	}

	private static ServerPlayer guest(MinecraftServer server) {
		return server.getPlayerList().getPlayers().get(1);
	}

	/** To the right of the owner, looking at the same part. */
	private static void standGuest(MinecraftServer server) {
		guest(server).teleportTo(server.overworld(), PartRig.CABLE.getX() + 1.4, PartRig.CABLE.getY(),
				PartRig.CABLE.getZ() + 2.5, Set.of(), 150.0F, 32.0F, true);
	}

	private static void faceStation(TestClient test) {
		test.onServer(server -> PartRig.player(server).teleportTo(server.overworld(), PartRig.CABLE.getX() + 0.5,
				PartRig.CABLE.getY(), PartRig.CABLE.getZ() + 2.5, Set.of(), -153.4F, 26.6F, true));
	}

	private static ItemStack ring(MinecraftServer server) {
		ItemStack ring = new ItemStack(RingContent.ring.get());
		GridLinkables.get(ring.getItem()).link(ring, GlobalPos.of(server.overworld().dimension(), ACCESS_POINT));
		MeRingItem.cards(ring).addItems(new ItemStack(RingContent.card(RingCard.HUD)));
		((MeRingItem) ring.getItem()).injectAEPower(ring, Double.MAX_VALUE, Actionable.MODULATE);
		return ring;
	}

	/** Whether this client knows that the other player wears a ring. */
	static boolean wearsRing(TestClient test) {
		return test.minecraft.level.players().stream().filter(player -> player != test.minecraft.player)
				.anyMatch(player -> player.getData(RingAttachments.LOOK).worn());
	}

	private static SecurityStationBlockEntity station(MinecraftServer server) {
		return (SecurityStationBlockEntity) server.overworld().getBlockEntity(STATION);
	}

	private static StationScreen station(TestClient test) {
		return (StationScreen) test.minecraft.gui.screen();
	}

	private static StockKeeperBlockEntity keeper(MinecraftServer server) {
		return (StockKeeperBlockEntity) server.overworld().getBlockEntity(PartRig.CABLE);
	}
}
