package com.fiw.synapse.neoforge.gametest;

import static com.fiw.synapse.neoforge.gametest.AutomationNetwork.check;
import static com.fiw.synapse.neoforge.gametest.SecurityNetwork.BOOT_TICKS;
import static com.fiw.synapse.neoforge.gametest.SecurityNetwork.CABLE;
import static com.fiw.synapse.neoforge.gametest.SecurityNetwork.STATION;
import static com.fiw.synapse.neoforge.gametest.SecurityNetwork.station;

import java.util.Map;
import java.util.UUID;

import com.fiw.synapse.community.CommunityContent;
import com.fiw.synapse.community.CommunityLogMenu;
import com.fiw.synapse.community.CommunityTerminalPart;
import com.fiw.synapse.crafting.queue.CraftingQueueBlockEntity;
import com.fiw.synapse.crafting.queue.CraftingQueueContent;
import com.fiw.synapse.security.GuardRules;
import com.fiw.synapse.security.MenuGuard;
import com.fiw.synapse.security.NetworkGuard;
import com.fiw.synapse.security.SecurityStationBlockEntity;
import com.fiw.synapse.security.StationPayloads;
import com.fiw.synapse.stock.StockContent;
import com.fiw.synapse.stock.StockKeeperBlockEntity;
import com.fiw.synapse.stock.StockRulePayload;

import com.mojang.authlib.GameProfile;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.permissions.PermissionSet;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

import net.neoforged.neoforge.common.util.FakePlayer;

import appeng.api.parts.IPartItem;
import appeng.api.stacks.AEItemKey;
import appeng.core.definitions.AEParts;

/**
 * Two players in the Stock Keeper and Crafting Queue screens while the Security Station changes:
 * a player who loses access (removed from the trust list, or locked out) must lose the open
 * screen and its rule packets, the owner keeps theirs, and a spectator cannot edit rules.
 */
final class MenuGuardTests {
	private static final BlockPos KEEPER = new BlockPos(2, 1, 2);
	private static final BlockPos QUEUE = new BlockPos(2, 2, 1);
	private static final AEItemKey IRON = AEItemKey.of(Items.IRON_INGOT);

	private MenuGuardTests() {
	}

	/** A test player standing next to the network whose spectator flag the test can set. */
	static final class Viewer extends FakePlayer {
		boolean spectator;
		boolean operator;

		Viewer(GameTestHelper helper, String name) {
			super((ServerLevel) helper.getLevel(), new GameProfile(UUID.randomUUID(), name));
			setPos(Vec3.atCenterOf(helper.absolutePos(CABLE)).add(0, 1, 0));
		}

		@Override
		public boolean isSpectator() {
			return spectator;
		}

		@Override
		public PermissionSet permissions() {
			return operator ? PermissionSet.ALL_PERMISSIONS : super.permissions();
		}

		/** Opens the menu as the server would, so packets with its id reach it. */
		<M extends AbstractContainerMenu> M open(M menu) {
			containerMenu = menu;
			return menu;
		}
	}

	/** Removing a player from the trust list, or turning lockdown on, takes their open screens away. */
	static void screensFollowTrustAndLockdown(GameTestHelper helper) {
		SecurityNetwork.build(helper, AEParts.TERMINAL.get());
		Viewer owner = new Viewer(helper, "Owner");
		Viewer friend = new Viewer(helper, "Friend");
		SecurityStationBlockEntity station = station(helper, STATION, owner);
		helper.setBlock(KEEPER, StockContent.block.get());
		helper.setBlock(QUEUE, CraftingQueueContent.block.get());
		StockKeeperBlockEntity keeper = helper.getBlockEntity(KEEPER, StockKeeperBlockEntity.class);
		CraftingQueueBlockEntity queue = helper.getBlockEntity(QUEUE, CraftingQueueBlockEntity.class);
		helper.startSequence()
				.thenIdle(BOOT_TICKS)
				.thenExecute(() -> {
					NetworkGuard guard = GuardRules.guardOf(keeper.getActionableNode());
					check(helper, guard != null && guard.station() == station, "the Stock Keeper is not guarded");
					check(helper, GuardRules.guardOf(queue.getActionableNode()) == guard,
							"the Crafting Queue is not on the guarded network");
					station.addTrusted(friend.getUUID(), friend.getGameProfile().name());
					keeper.setRuleKey(0, IRON);

					var friendKeeper = keeper.createMenu(1, friend.getInventory(), friend);
					var friendQueue = queue.createMenu(2, friend.getInventory(), friend);
					var ownerKeeper = keeper.createMenu(3, owner.getInventory(), owner);
					check(helper, friendKeeper.stillValid(friend) && friendQueue.stillValid(friend)
							&& ownerKeeper.stillValid(owner), "a trusted player's screen is closed");
					friend.open(friendKeeper);
					new StockRulePayload(1, 0, StockRulePayload.Field.TARGET, 100, IRON).apply(friend);
					check(helper, keeper.rules().target(0) == 100, "a trusted player's edit was refused");

					// The owner removes the friend through the station screen.
					var ownerStation = owner.open(station.createMenu(4, owner.getInventory(), owner));
					new StationPayloads.Change(4, false, friend.getUUID()).apply(owner);
					check(helper, !station.trust().isTrusted(friend.getUUID()), "the friend is still trusted");
					check(helper, !friendKeeper.stillValid(friend), "the Stock Keeper stayed open after removal");
					check(helper, !friendQueue.stillValid(friend), "the Crafting Queue stayed open after removal");
					check(helper, MenuGuard.guardOf(friendKeeper) == guard,
							"the guard does not know the Stock Keeper screen, so it cannot close it");
					new StockRulePayload(1, 0, StockRulePayload.Field.TARGET, 200, IRON).apply(friend);
					check(helper, keeper.rules().target(0) == 100, "a removed player still edits rules");

					// Trusted again, then the owner locks the network down.
					station.addTrusted(friend.getUUID(), friend.getGameProfile().name());
					check(helper, friendKeeper.stillValid(friend), "a re-trusted player is still refused");
					owner.open(ownerStation);
					new StationPayloads.SetLockdown(4, true).apply(owner);
					check(helper, station.isLockdown(), "lockdown did not turn on");
					check(helper, !friendKeeper.stillValid(friend), "the Stock Keeper stayed open in lockdown");
					check(helper, !friendQueue.stillValid(friend), "the Crafting Queue stayed open in lockdown");
					new StockRulePayload(1, 0, StockRulePayload.Field.TARGET, 300, IRON).apply(friend);
					check(helper, keeper.rules().target(0) == 100, "a locked out player still edits rules");

					check(helper, ownerKeeper.stillValid(owner), "lockdown closed the owner's Stock Keeper");
					owner.open(ownerKeeper);
					new StockRulePayload(3, 0, StockRulePayload.Field.TARGET, 400, IRON).apply(owner);
					check(helper, keeper.rules().target(0) == 400, "the owner's edit was refused in lockdown");
				})
				.thenSucceed();
	}

	/** Vanilla ignores a spectator's clicks; the rule packets must too. */
	static void spectatorCannotEditRules(GameTestHelper helper) {
		SecurityNetwork.build(helper, AEParts.TERMINAL.get());
		Viewer viewer = new Viewer(helper, "Viewer");
		helper.setBlock(KEEPER, StockContent.block.get());
		StockKeeperBlockEntity keeper = helper.getBlockEntity(KEEPER, StockKeeperBlockEntity.class);
		helper.startSequence()
				.thenIdle(BOOT_TICKS)
				.thenExecute(() -> {
					keeper.setRuleKey(0, IRON);
					var menu = viewer.open(keeper.createMenu(1, viewer.getInventory(), viewer));
					new StockRulePayload(1, 0, StockRulePayload.Field.TARGET, 100, IRON).apply(viewer);
					check(helper, keeper.rules().target(0) == 100, "a player's edit was refused");
					viewer.spectator = true;
					check(helper, !menu.stillValid(viewer), "the Stock Keeper stays open for a spectator");
					new StockRulePayload(1, 0, StockRulePayload.Field.TARGET, 200, IRON).apply(viewer);
					check(helper, keeper.rules().target(0) == 100, "a spectator edited a rule");
				})
				.thenSucceed();
	}

	/** The log names other players and what they took, so it closes like every other screen of the part. */
	@SuppressWarnings("unchecked")
	static void communityLogNeedsReach(GameTestHelper helper) {
		CommunityTerminalPart part = SecurityNetwork.build(helper,
				(IPartItem<CommunityTerminalPart>) CommunityContent.item.get());
		Viewer viewer = new Viewer(helper, "Viewer");
		helper.startSequence()
				.thenIdle(BOOT_TICKS)
				.thenExecute(() -> {
					var log = new CommunityLogMenu(CommunityContent.logMenu.get(), 1, viewer.getInventory(), part);
					check(helper, log.stillValid(viewer), "the log is closed next to the terminal");
					viewer.spectator = true;
					check(helper, !log.stillValid(viewer), "the log stays open for a spectator");
					viewer.spectator = false;
					viewer.setPos(viewer.position().add(0, 100, 0));
					check(helper, !log.stillValid(viewer), "the log stays open 100 blocks away");
				})
				.thenSucceed();
	}

	/** Other mods lengthen the arm of a player. Every screen has to follow it, not only those of the parts. */
	static void screensFollowLongReach(GameTestHelper helper) {
		SecurityNetwork.build(helper, AEParts.TERMINAL.get());
		Viewer owner = new Viewer(helper, "Owner");
		SecurityStationBlockEntity station = station(helper, STATION, owner);
		helper.setBlock(KEEPER, StockContent.block.get());
		helper.setBlock(QUEUE, CraftingQueueContent.block.get());
		StockKeeperBlockEntity keeper = helper.getBlockEntity(KEEPER, StockKeeperBlockEntity.class);
		CraftingQueueBlockEntity queue = helper.getBlockEntity(QUEUE, CraftingQueueBlockEntity.class);
		helper.startSequence()
				.thenIdle(BOOT_TICKS)
				.thenExecute(() -> {
					var menus = Map.of("Security Station", station.createMenu(1, owner.getInventory(), owner),
							"Stock Keeper", keeper.createMenu(2, owner.getInventory(), owner),
							"Crafting Queue", queue.createMenu(3, owner.getInventory(), owner));
					owner.setPos(owner.position().add(0, 14, 0));
					menus.forEach((name, menu) -> check(helper, !menu.stillValid(owner),
							name + " stays open 14 blocks away"));
					owner.getAttribute(Attributes.BLOCK_INTERACTION_RANGE).setBaseValue(20);
					menus.forEach((name, menu) -> check(helper, menu.stillValid(owner),
							name + " closes though the player reaches it"));
				})
				.thenSucceed();
	}
}
