package com.fiw.synapse.neoforge.gametest;

import static com.fiw.synapse.neoforge.gametest.AutomationNetwork.check;
import static com.fiw.synapse.neoforge.gametest.SecurityNetwork.BOOT_TICKS;
import static com.fiw.synapse.neoforge.gametest.SecurityNetwork.CABLE;
import static com.fiw.synapse.neoforge.gametest.SecurityNetwork.STATION;
import static com.fiw.synapse.neoforge.gametest.SecurityNetwork.station;

import java.util.UUID;
import java.util.function.Consumer;

import org.jetbrains.annotations.Nullable;

import com.mojang.authlib.GameProfile;

import com.fiw.synapse.admin.FeatureToggleManager;
import com.fiw.synapse.bus.BusContent;
import com.fiw.synapse.bus.RuleBusMenu;
import com.fiw.synapse.bus.RuleBusPayload;
import com.fiw.synapse.bus.RuleImportBusPart;
import com.fiw.synapse.community.CommunityContent;
import com.fiw.synapse.community.CommunityTerminalMenu;
import com.fiw.synapse.community.CommunityTerminalPart;
import com.fiw.synapse.core.admin.FeatureId;
import com.fiw.synapse.holo.HoloContent;
import com.fiw.synapse.security.StationPayloads;

import io.netty.channel.ChannelFutureListener;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.protocol.Packet;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.phys.Vec3;

import appeng.api.parts.IPartItem;
import appeng.core.definitions.AEParts;
import appeng.core.network.serverbound.SwitchGuisPacket;
import appeng.menu.ISubMenu;
import appeng.menu.MenuOpener;
import appeng.menu.implementations.PriorityMenu;
import appeng.menu.locator.MenuHostLocator;
import appeng.menu.locator.MenuLocators;
import appeng.menu.me.common.MEStorageMenu;
import appeng.menu.me.crafting.CraftingStatusMenu;

/**
 * Hardening round 28: AE2's own screens opened from our devices have none of our checks inside,
 * so a player really on the server's player list must lose them like our own screens. And two
 * players who press the same switch on stale screens both get what they asked for.
 */
final class HardeningRound28Tests {
	private static final int CLOSE_TICKS = 3;

	private HardeningRound28Tests() {
	}

	/** A player on the server's player list, so the server tick checks the open screen. */
	private static final class Joined extends ServerPlayer {
		boolean spectator;

		private Joined(GameTestHelper helper, CommonListenerCookie cookie) {
			super(helper.getLevel().getServer(), helper.getLevel(), cookie.gameProfile(), cookie.clientInformation());
		}

		static Joined join(GameTestHelper helper, String name) {
			var cookie = CommonListenerCookie.createInitial(new GameProfile(UUID.randomUUID(), name), false);
			Joined player = new Joined(helper, cookie);
			var connection = TestConnections.open();
			helper.getLevel().getServer().getPlayerList().placeNewPlayer(connection, player, cookie);
			// No client answers here, so NeoForge would refuse to send it our packets.
			player.connection = new ServerGamePacketListenerImpl(helper.getLevel().getServer(), connection, player,
					cookie) {
				@Override
				public void send(Packet<?> packet, @Nullable ChannelFutureListener listener) {
				}
			};
			return player;
		}

		@Override
		public boolean isSpectator() {
			return spectator;
		}

		void leave() {
			level().getServer().getPlayerList().remove(this);
		}
	}

	private static Vec3 near(GameTestHelper helper, BlockPos pos) {
		return Vec3.atCenterOf(helper.absolutePos(pos)).add(0, 1, 0);
	}

	private static void open(GameTestHelper helper, Joined player, MenuType<?> type, MenuHostLocator host) {
		MenuOpener.open(type, player, host);
		check(helper, player.containerMenu.getType() == type, "the screen did not open");
	}

	private static boolean closed(Joined player) {
		return player.containerMenu == player.inventoryMenu;
	}

	/** AE2's priority screen on a Rule bus closes when its viewer walks off. */
	static void subScreenClosesWhenFar(GameTestHelper helper) {
		priorityScreenCloses(helper, "Far28", player -> player.setPos(player.position().add(40, 0, 0)),
				"the priority screen of a Rule bus stayed open 40 blocks away");
	}

	/** And when its viewer turns spectator: vanilla stops only a spectator's clicks. */
	static void subScreenClosesForSpectator(GameTestHelper helper) {
		priorityScreenCloses(helper, "Spectator28", player -> player.spectator = true,
				"the priority screen of a Rule bus stayed open for a spectator");
	}

	private static void priorityScreenCloses(GameTestHelper helper, String name,
			Consumer<Joined> loseAccess, String failure) {
		var bus = (RuleImportBusPart) SecurityNetwork.build(helper, (IPartItem<?>) BusContent.importBus.get());
		Joined player = Joined.join(helper, name);
		player.setPos(near(helper, CABLE));
		helper.startSequence()
				.thenIdle(BOOT_TICKS)
				.thenExecute(() -> open(helper, player, PriorityMenu.TYPE, MenuLocators.forPart(bus)))
				.thenIdle(CLOSE_TICKS)
				.thenExecute(() -> {
					check(helper, !closed(player), "the priority screen closed on a player who may use it");
					loseAccess.accept(player);
				})
				.thenIdle(CLOSE_TICKS)
				.thenExecute(() -> {
					boolean gone = closed(player);
					player.leave();
					check(helper, gone, failure);
				})
				.thenSucceed();
	}

	/** AE2's crafting status on a Holo Terminal closes when an admin turns the Holo Terminal off. */
	static void subScreensFollowDevice(GameTestHelper helper) {
		SecurityNetwork.build(helper, AEParts.TERMINAL.get());
		helper.setBlock(STATION, HoloContent.block.get());
		Joined player = Joined.join(helper, "Holo28");
		player.setPos(near(helper, STATION));
		helper.startSequence()
				.thenIdle(BOOT_TICKS)
				.thenExecute(() -> open(helper, player, CraftingStatusMenu.TYPE,
						MenuLocators.forBlockEntity(helper.getLevel().getBlockEntity(helper.absolutePos(STATION)))))
				.thenIdle(CLOSE_TICKS)
				.thenExecute(() -> {
					check(helper, !closed(player), "the crafting status closed on a player who may use it");
					FeatureToggleManager.setEnabled(FeatureId.HOLO_TERMINAL.id(), false);
				})
				.thenIdle(CLOSE_TICKS)
				.thenExecute(() -> {
					boolean gone = closed(player);
					FeatureToggleManager.setEnabled(FeatureId.HOLO_TERMINAL.id(), true);
					player.leave();
					check(helper, gone, "the crafting status of a switched-off Holo Terminal stayed open");
				})
				.thenSucceed();
	}

	/** A forged packet cannot swap the Community Terminal's screen for AE2's plain terminal on the same part. */
	@SuppressWarnings("unchecked")
	static void forgedTerminalOnCommunity(GameTestHelper helper) {
		var owner = SecurityNetwork.player(helper, "Owner28");
		var terminal = SecurityNetwork.build(helper, (IPartItem<CommunityTerminalPart>) CommunityContent.item.get(),
				owner);
		Joined visitor = Joined.join(helper, "Visitor28");
		visitor.setPos(near(helper, CABLE));
		helper.startSequence()
				.thenIdle(BOOT_TICKS)
				.thenExecute(() -> {
					open(helper, visitor, CommunityContent.menu.get(), MenuLocators.forPart(terminal));
					var plain = (MenuType<? extends ISubMenu>) (MenuType<?>) MEStorageMenu.TYPE;
					SwitchGuisPacket.openSubMenu(plain).handleOnServer(visitor);
					AbstractContainerMenu now = visitor.containerMenu;
					visitor.leave();
					check(helper, !(now instanceof MEStorageMenu) || now instanceof CommunityTerminalMenu,
							"a visitor got AE2's plain terminal, which lists every craftable item");
				})
				.thenSucceed();
	}

	/** Owner and operator both press "lock" (or two players "turn the bound on"): it ends up on, not off again. */
	static void twoPlayersSameSwitch(GameTestHelper helper) {
		var bus = (RuleImportBusPart) SecurityNetwork.build(helper, (IPartItem<?>) BusContent.importBus.get());
		var owner = new MenuGuardTests.Viewer(helper, "Owner28");
		var operator = new MenuGuardTests.Viewer(helper, "Operator28");
		operator.operator = true;
		var station = station(helper, STATION, owner);
		helper.startSequence()
				.thenIdle(BOOT_TICKS)
				.thenExecute(() -> {
					station.addTrusted(operator.getUUID(), "Operator28");
					owner.open(new RuleBusMenu(BusContent.menu.get(), 1, owner.getInventory(), bus));
					operator.open(new RuleBusMenu(BusContent.menu.get(), 1, operator.getInventory(), bus));
					new RuleBusPayload(1, RuleBusPayload.Op.BOUND_ON).apply(owner);
					new RuleBusPayload(1, RuleBusPayload.Op.BOUND_ON).apply(operator);
					check(helper, bus.boundEnabled(), "the second player turned the bound off again");
					new RuleBusPayload(1, RuleBusPayload.Op.BOUND_OFF).apply(owner);
					check(helper, !bus.boundEnabled(), "the bound does not turn off");

					owner.open(station.createMenu(2, owner.getInventory(), owner));
					operator.open(station.createMenu(2, operator.getInventory(), operator));
					new StationPayloads.SetLockdown(2, true).apply(owner);
					new StationPayloads.SetLockdown(2, true).apply(operator);
					check(helper, station.isLockdown(), "the second player unlocked the network again");
					new StationPayloads.SetLockdown(2, false).apply(operator);
					check(helper, !station.isLockdown(), "lockdown does not turn off");
				})
				.thenSucceed();
	}
}
