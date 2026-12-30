package com.fiw.synapse.neoforge.gametest;

import static com.fiw.synapse.neoforge.gametest.AutomationNetwork.check;

import com.fiw.synapse.community.CommunityContent;
import com.fiw.synapse.community.CommunityTerminalPart;
import com.fiw.synapse.core.security.LogEntry;
import com.fiw.synapse.security.SecurityStationBlockEntity;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import appeng.api.config.Actionable;
import appeng.api.features.GridLinkables;
import appeng.api.networking.security.IActionSource;
import appeng.api.parts.IPartItem;
import appeng.api.parts.PartHelper;
import appeng.api.stacks.AEItemKey;
import appeng.api.storage.MEStorage;
import appeng.api.util.AEColor;
import appeng.core.definitions.AEBlocks;
import appeng.core.definitions.AEItems;
import appeng.core.definitions.AEParts;
import appeng.helpers.WirelessTerminalMenuHost;
import appeng.items.tools.powered.WirelessTerminalItem;
import appeng.menu.locator.MenuLocators;
import appeng.parts.reporting.ConversionMonitorPart;
import appeng.parts.reporting.ItemTerminalPart;

/** The Security Station's guard on items that move without a screen, as wireless cards and armor of add-ons do. */
final class NetworkDoorTests {
	private static final AEItemKey IRON = AEItemKey.of(Items.IRON_INGOT);

	/** What a restock or magnet card does: straight into the storage, in the player's name. */
	static void onlyTrustedPlayersMoveItems(GameTestHelper helper) {
		ItemTerminalPart terminal = SecurityNetwork.build(helper, AEParts.TERMINAL.get());
		ServerPlayer owner = SecurityNetwork.player(helper, "OwnerDoor");
		ServerPlayer friend = SecurityNetwork.player(helper, "FriendDoor");
		ServerPlayer stranger = SecurityNetwork.player(helper, "StrangerDoor");
		SecurityStationBlockEntity station = SecurityNetwork.station(helper, SecurityNetwork.STATION, owner);
		station.addTrusted(friend.getUUID(), "FriendDoor");
		helper.startSequence()
				.thenIdle(SecurityNetwork.BOOT_TICKS)
				.thenExecute(() -> {
					SecurityNetwork.insert(helper, terminal, IRON, 100);
					expect(helper, terminal, stranger, 0);
					check(helper, station.log().lines().isEmpty(), "a refused move was logged");
					expect(helper, terminal, friend, 10);
					var lines = station.log().lines();
					check(helper, lines.size() == 2 && lines.getLast().action() == LogEntry.Action.TAKE
							&& lines.getLast().amount() == 10 && lines.getLast().player().equals(friend.getUUID())
							&& lines.getFirst().action() == LogEntry.Action.INSERT, "logged " + lines);
					station.removeTrusted(friend.getUUID());
					expect(helper, terminal, friend, 0);
					station.addTrusted(friend.getUUID(), "FriendDoor");
					station.setLockdown(true);
					expect(helper, terminal, friend, 0);
					expect(helper, terminal, owner, 10);
					helper.destroyBlock(SecurityNetwork.STATION);
				})
				.thenIdle(5)
				.thenExecute(() -> expect(helper, terminal, stranger, 10))
				.thenSucceed();
	}

	/** AE2 itself puts a stack dropped on a wireless terminal in the inventory into the network. */
	static void strangersTerminalTakesNothing(GameTestHelper helper) {
		RingRig rig = RingRig.build(helper);
		ServerPlayer owner = SecurityNetwork.player(helper, "OwnerDrop");
		ServerPlayer stranger = SecurityNetwork.player(helper, "StrangerDrop");
		SecurityNetwork.station(helper, RingRig.DRIVE.east(), owner);
		helper.startSequence()
				.thenIdle(RingRig.BOOT_TICKS)
				.thenExecute(() -> {
					rig.grid();
					long refused = drop(helper, stranger);
					check(helper, refused == 0 && rig.stored(IRON) == 0, "a stranger put in " + refused);
					long taken = drop(helper, owner);
					check(helper, taken == 5 && rig.stored(IRON) == 5, "the owner put in " + taken);
				})
				.thenSucceed();
	}

	private static long drop(GameTestHelper helper, ServerPlayer player) {
		BlockPos access = helper.absolutePos(RingRig.ACCESS_POINT);
		player.setPos(access.getX(), access.getY() + 1, access.getZ());
		ItemStack stack = AEItems.WIRELESS_TERMINAL.stack();
		var item = (WirelessTerminalItem) stack.getItem();
		GridLinkables.get(item).link(stack, GlobalPos.of(helper.getLevel().dimension(), access));
		item.injectAEPower(stack, Double.MAX_VALUE, Actionable.MODULATE);
		player.getInventory().setItem(0, stack);
		var host = (WirelessTerminalMenuHost<?>) item.getMenuHost(player, MenuLocators.forInventorySlot(0), null);
		check(helper, host.getLinkStatus().connected(), "the terminal has no connection");
		return host.insert(player, IRON, 5, Actionable.MODULATE);
	}

	/** Strangers keep the public items of a Community Terminal, and lockdown takes those too. */
	@SuppressWarnings("unchecked")
	static void communityTerminalStaysOpen(GameTestHelper helper) {
		CommunityTerminalPart terminal = SecurityNetwork.build(helper,
				(IPartItem<CommunityTerminalPart>) CommunityContent.item.get());
		ServerPlayer owner = SecurityNetwork.player(helper, "OwnerPublic");
		ServerPlayer stranger = SecurityNetwork.player(helper, "StrangerPublic");
		SecurityStationBlockEntity station = SecurityNetwork.station(helper, SecurityNetwork.STATION, owner);
		helper.startSequence()
				.thenIdle(SecurityNetwork.BOOT_TICKS)
				.thenExecute(() -> {
					SecurityNetwork.insert(helper, terminal, IRON, 100);
					MEStorage storage = SecurityNetwork.grid(helper, terminal).getStorageService().getInventory();
					IActionSource source = IActionSource.ofPlayer(stranger, terminal);
					check(helper, storage.extract(IRON, 5, Actionable.MODULATE, source) == 5, "the terminal gives nothing");
					check(helper, station.log().lines().isEmpty(), "its screen logs already, this is a second line");
					station.setLockdown(true);
					check(helper, storage.extract(IRON, 5, Actionable.MODULATE, source) == 0, "open during lockdown");
				})
				.thenSucceed();
	}

	/** A network that shows the guarded one through a storage bus is a door its owner built: it stays open. */
	static void networkBehindAStorageBusStaysOpen(GameTestHelper helper) {
		ItemTerminalPart terminal = SecurityNetwork.build(helper, AEParts.TERMINAL.get());
		ServerPlayer owner = SecurityNetwork.player(helper, "OwnerSubnet");
		ServerPlayer stranger = SecurityNetwork.player(helper, "StrangerSubnet");
		SecurityNetwork.station(helper, SecurityNetwork.STATION, owner);
		helper.setBlock(SecurityNetwork.CABLE.south(), AEBlocks.INTERFACE.block());
		BlockPos outside = SecurityNetwork.CABLE.south(2);
		var cable = PartHelper.setPart(helper.getLevel(), helper.absolutePos(outside), null, null,
				AEParts.GLASS_CABLE.item(AEColor.TRANSPARENT));
		PartHelper.setPart(helper.getLevel(), helper.absolutePos(outside), Direction.NORTH, null, AEParts.STORAGE_BUS.get());
		helper.setBlock(outside.south(), AEBlocks.CREATIVE_ENERGY_CELL.block());
		helper.startSequence()
				.thenIdle(SecurityNetwork.BOOT_TICKS)
				.thenExecute(() -> SecurityNetwork.insert(helper, terminal, IRON, 100))
				.thenIdle(20)
				.thenExecute(() -> {
					var front = cable.getGridNode().getGrid();
					check(helper, front != SecurityNetwork.grid(helper, terminal), "one network, not two");
					long taken = front.getStorageService().getInventory().extract(IRON, 5, Actionable.MODULATE,
							IActionSource.ofPlayer(stranger));
					check(helper, taken == 5, "got " + taken + " through the storage bus");
				})
				.thenSucceed();
	}

	/** Items clicked out of a Conversion Monitor are in the log, one line for each kind of move. */
	@SuppressWarnings("unchecked")
	static void conversionMonitorIsLogged(GameTestHelper helper) {
		ConversionMonitorPart monitor = SecurityNetwork.build(helper,
				(IPartItem<ConversionMonitorPart>) AEParts.CONVERSION_MONITOR.get());
		ServerPlayer owner = SecurityNetwork.player(helper, "OwnerMonitor");
		SecurityStationBlockEntity station = SecurityNetwork.station(helper, SecurityNetwork.STATION, owner);
		helper.startSequence()
				.thenIdle(SecurityNetwork.BOOT_TICKS)
				.thenExecute(() -> {
					SecurityNetwork.insert(helper, monitor, IRON, 100);
					long taken = SecurityNetwork.grid(helper, monitor).getStorageService().getInventory().extract(IRON, 64,
							Actionable.MODULATE, IActionSource.ofPlayer(owner, monitor));
					var lines = station.log().lines();
					check(helper, taken == 64 && lines.size() == 1 && lines.getFirst().amount() == 64, "logged " + lines);
				})
				.thenSucceed();
	}

	/** Takes ten and puts back what came, as an add-on does without a screen. */
	private static void expect(GameTestHelper helper, ItemTerminalPart terminal, ServerPlayer player, long amount) {
		MEStorage storage = SecurityNetwork.grid(helper, terminal).getStorageService().getInventory();
		IActionSource source = IActionSource.ofPlayer(player);
		String name = player.getGameProfile().getName();
		check(helper, storage.extract(IRON, 10, Actionable.SIMULATE, source) == amount, name + " sees another amount");
		long taken = storage.extract(IRON, 10, Actionable.MODULATE, source);
		check(helper, taken == amount, name + " took " + taken + ", not " + amount);
		long put = storage.insert(IRON, 10, Actionable.MODULATE, source);
		check(helper, put == amount, name + " put in " + put + ", not " + amount);
	}

	private NetworkDoorTests() {
	}
}
