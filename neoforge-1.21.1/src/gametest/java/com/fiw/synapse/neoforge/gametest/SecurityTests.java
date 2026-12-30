package com.fiw.synapse.neoforge.gametest;

import static com.fiw.synapse.neoforge.gametest.AutomationNetwork.check;
import static com.fiw.synapse.neoforge.gametest.SecurityNetwork.BOOT_TICKS;
import static com.fiw.synapse.neoforge.gametest.SecurityNetwork.CABLE;
import static com.fiw.synapse.neoforge.gametest.SecurityNetwork.STATION;
import static com.fiw.synapse.neoforge.gametest.SecurityNetwork.grid;
import static com.fiw.synapse.neoforge.gametest.SecurityNetwork.player;
import static com.fiw.synapse.neoforge.gametest.SecurityNetwork.station;

import java.util.Map;

import com.fiw.synapse.core.security.LogEntry;
import com.fiw.synapse.security.GuardRules;
import com.fiw.synapse.security.NetworkGuard;
import com.fiw.synapse.security.SecurityStationBlockEntity;
import com.mojang.authlib.GameProfile;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

import net.neoforged.neoforge.common.CommonHooks;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.entity.player.PlayerContainerEvent;

import appeng.api.networking.IGridNode;
import appeng.api.parts.IPart;
import appeng.api.stacks.AEItemKey;
import appeng.core.definitions.AEParts;
import appeng.helpers.InventoryAction;
import appeng.menu.me.common.MEStorageMenu;
import appeng.parts.reporting.ItemTerminalPart;

/** The Security Station on a real network: who may open screens, join devices, break blocks, and what is logged. */
final class SecurityTests {
	private static final AEItemKey IRON = AEItemKey.of(Items.IRON_INGOT);

	private SecurityTests() {
	}

	/** An AE2 terminal opened by a stranger is closed at once; the owner and trusted players keep theirs. */
	static void strangerCannotOpen(GameTestHelper helper) {
		ItemTerminalPart terminal = SecurityNetwork.build(helper, AEParts.TERMINAL.get());
		ServerPlayer owner = player(helper, "Owner");
		ServerPlayer stranger = player(helper, "Stranger");
		SecurityStationBlockEntity station = station(helper, STATION, owner);
		helper.startSequence()
				.thenIdle(BOOT_TICKS)
				.thenExecute(() -> {
					NetworkGuard guard = NetworkGuard.of(grid(helper, terminal));
					check(helper, guard.isGuarded() && guard.station() == station, "the station is not guarding");
					check(helper, station.status() == SecurityStationBlockEntity.Status.GUARDING, "" + station.status());
					check(helper, !open(stranger, terminal), "a stranger kept an AE2 terminal open");
					check(helper, open(owner, terminal), "the owner was refused");
					check(helper, !GuardRules.mayBreak(stranger, helper.getLevel(), helper.absolutePos(CABLE)),
							"a stranger may break the cable");
					check(helper, !GuardRules.mayBreak(stranger, helper.getLevel(), helper.absolutePos(STATION)),
							"a stranger may break the station");
					check(helper, GuardRules.mayBreak(owner, helper.getLevel(), helper.absolutePos(STATION)),
							"the owner may not break the station");
					station.addTrusted(stranger.getUUID(), stranger.getGameProfile().getName());
					check(helper, open(stranger, terminal), "a trusted player was refused");
					station.removeTrusted(stranger.getUUID());
					check(helper, !open(stranger, terminal), "a removed player kept access");
				})
				.thenSucceed();
	}

	/** Members who changed their Minecraft name are shown under the new one after their next click on the network. */
	static void renamedMembersShowNewName(GameTestHelper helper) {
		SecurityNetwork.build(helper, AEParts.TERMINAL.get());
		ServerPlayer owner = player(helper, "Owner");
		ServerPlayer friend = player(helper, "Friend");
		SecurityStationBlockEntity station = station(helper, STATION, owner);
		station.addTrusted(friend.getUUID(), "Friend");
		helper.startSequence()
				.thenIdle(BOOT_TICKS)
				.thenExecute(() -> {
					int before = station.version();
					click(helper, owner);
					check(helper, station.version() == before, "an unchanged name counted as an edit");
					click(helper, new FakePlayer(helper.getLevel(), new GameProfile(owner.getUUID(), "Owner2")));
					click(helper, new FakePlayer(helper.getLevel(), new GameProfile(friend.getUUID(), "Friend2")));
					click(helper, player(helper, "Stranger"));
					check(helper, station.trust().ownerName().equals("Owner2"), "owner: " + station.trust().ownerName());
					check(helper, station.trust().trusted().equals(Map.of(friend.getUUID(), "Friend2")),
							"trusted: " + station.trust().trusted());
				})
				.thenSucceed();
	}

	private static void click(GameTestHelper helper, ServerPlayer player) {
		BlockPos cable = helper.absolutePos(CABLE);
		CommonHooks.onRightClickBlock(player, InteractionHand.MAIN_HAND, cable,
				new BlockHitResult(Vec3.atCenterOf(cable), Direction.UP, cable, false));
	}

	/** Without a station nobody is checked: the same stranger keeps the terminal open. */
	static void unguardedNetworkIsOpen(GameTestHelper helper) {
		ItemTerminalPart terminal = SecurityNetwork.build(helper, AEParts.TERMINAL.get());
		ServerPlayer stranger = player(helper, "Stranger");
		helper.startSequence()
				.thenIdle(BOOT_TICKS)
				.thenExecute(() -> {
					check(helper, !NetworkGuard.of(grid(helper, terminal)).isGuarded(), "guarded without a station");
					check(helper, open(stranger, terminal), "refused on an open network");
				})
				.thenSucceed();
	}

	/** Opens the terminal's menu the way the server does and reports whether it stayed open. */
	private static boolean open(ServerPlayer player, ItemTerminalPart terminal) {
		MEStorageMenu menu = new MEStorageMenu(MEStorageMenu.TYPE, 1, player.getInventory(), terminal);
		player.containerMenu = menu;
		NeoForge.EVENT_BUS.post(new PlayerContainerEvent.Open(player, menu));
		boolean open = player.containerMenu == menu;
		player.containerMenu = player.inventoryMenu;
		return open;
	}

	/** A stranger's cable next to the network is left on its own; a trusted player's cable joins. */
	static void strangerCableIsCut(GameTestHelper helper) {
		ItemTerminalPart terminal = SecurityNetwork.build(helper, AEParts.TERMINAL.get());
		ServerPlayer owner = player(helper, "Owner");
		ServerPlayer stranger = player(helper, "Stranger");
		ServerPlayer friend = player(helper, "Friend");
		station(helper, STATION, owner);
		IPart[] placed = new IPart[2];
		helper.startSequence()
				.thenIdle(BOOT_TICKS)
				.thenExecute(() -> {
					SecurityStationBlockEntity station = NetworkGuard.of(grid(helper, terminal)).station();
					station.addTrusted(friend.getUUID(), friend.getGameProfile().getName());
					placed[0] = SecurityNetwork.cable(helper, CABLE.south(), stranger);
					placed[1] = SecurityNetwork.cable(helper, CABLE.above(), friend);
				})
				.thenIdle(5)
				.thenExecute(() -> {
					var network = grid(helper, terminal);
					IGridNode cut = placed[0].getGridNode();
					check(helper, cut != null && cut.getGrid() != network, "the stranger's cable joined");
					check(helper, cut.getConnections().isEmpty(), "the stranger's cable is still linked");
					check(helper, placed[1].getGridNode().getGrid() == network, "the trusted player's cable was cut");
					check(helper, terminal.getGridNode().getGrid() == network, "a device placed before the station was cut");
				})
				.thenSucceed();
	}

	/** Taking and putting back through an AE2 terminal is logged, with exact amounts and nothing lost. */
	static void terminalActionsAreLogged(GameTestHelper helper) {
		ItemTerminalPart terminal = SecurityNetwork.build(helper, AEParts.TERMINAL.get());
		ServerPlayer owner = player(helper, "Owner");
		SecurityStationBlockEntity station = station(helper, STATION, owner);
		helper.startSequence()
				.thenIdle(BOOT_TICKS)
				.thenExecute(() -> {
					SecurityNetwork.insert(helper, terminal, IRON, 100);
					// Machines and other sources without a player are not logged.
					check(helper, station.log().lines().isEmpty(), "a machine insert was logged");
					var menu = new TestMenu(owner, terminal);
					menu.broadcastChanges();
					menu.click(owner, IRON, InventoryAction.SHIFT_CLICK);
					check(helper, owner.getInventory().countItem(Items.IRON_INGOT) == 64,
							"the player got " + owner.getInventory().countItem(Items.IRON_INGOT));
					check(helper, SecurityNetwork.stored(helper, terminal, IRON) == 36, "the network kept "
							+ SecurityNetwork.stored(helper, terminal, IRON));
					var take = station.log().lines().getFirst();
					check(helper, take.action() == LogEntry.Action.TAKE && take.amount() == 64
							&& take.player().equals(owner.getUUID()) && take.key().equals(IRON), "logged " + take);
					menu.setCarried(new ItemStack(Items.IRON_INGOT, 10));
					menu.click(owner, null, InventoryAction.PICKUP_OR_SET_DOWN);
					var insert = station.log().lines().getFirst();
					check(helper, insert.action() == LogEntry.Action.INSERT && insert.amount() == 10, "logged " + insert);
					check(helper, SecurityNetwork.stored(helper, terminal, IRON) == 46, "the network has "
							+ SecurityNetwork.stored(helper, terminal, IRON));
					check(helper, menu.getCarried().isEmpty(), "the carried stack was kept");
				})
				.thenSucceed();
	}

	/** Gives the test access to the terminal click AE2 runs for a client's click. */
	static final class TestMenu extends MEStorageMenu {
		TestMenu(ServerPlayer player, ItemTerminalPart terminal) {
			super(MEStorageMenu.TYPE, 1, player.getInventory(), terminal);
		}

		void click(ServerPlayer player, AEItemKey key, InventoryAction action) {
			handleNetworkInteraction(player, key, action);
		}
	}
}
