package com.fiw.synapse.neoforge.gametest;

import static com.fiw.synapse.neoforge.gametest.AutomationNetwork.check;
import static com.fiw.synapse.neoforge.gametest.SecurityNetwork.BOOT_TICKS;
import static com.fiw.synapse.neoforge.gametest.SecurityNetwork.CABLE;
import static com.fiw.synapse.neoforge.gametest.SecurityNetwork.STATION;
import static com.fiw.synapse.neoforge.gametest.SecurityNetwork.station;

import java.util.List;
import java.util.Optional;

import com.fiw.synapse.grid.PartTarget;
import com.fiw.synapse.bus.BusContent;
import com.fiw.synapse.bus.RuleBusMenu;
import com.fiw.synapse.bus.RuleBusPayload;
import com.fiw.synapse.bus.RuleImportBusPart;
import com.fiw.synapse.community.CommunityContent;
import com.fiw.synapse.community.CommunityLogMenu;
import com.fiw.synapse.community.CommunityTerminalMenu;
import com.fiw.synapse.community.CommunityTerminalPart;
import com.fiw.synapse.crafting.CraftingWatchdogMenu;
import com.fiw.synapse.crafting.CraftingWatchdogPart;
import com.fiw.synapse.crafting.WatchdogContent;
import com.fiw.synapse.crafting.queue.CraftingQueueActionPayload;
import com.fiw.synapse.crafting.queue.CraftingQueueBlockEntity;
import com.fiw.synapse.crafting.queue.CraftingQueueContent;
import com.fiw.synapse.emitter.AnalogLevelEmitterMenu;
import com.fiw.synapse.emitter.AnalogLevelEmitterPart;
import com.fiw.synapse.emitter.EmitterContent;
import com.fiw.synapse.farming.FarmingContent;
import com.fiw.synapse.farming.HarvestPlaneMenu;
import com.fiw.synapse.farming.HarvestPlanePart;
import com.fiw.synapse.security.GuardRules;
import com.fiw.synapse.security.SecurityStationBlockEntity;
import com.fiw.synapse.security.StationPayloads;
import com.fiw.synapse.stock.StockContent;
import com.fiw.synapse.stock.StockKeeperBlockEntity;
import com.fiw.synapse.stock.StockRulePayload;
import com.fiw.synapse.terminal.EmitterEditPayload;
import com.fiw.synapse.terminal.EmitterTerminalMenu;
import com.fiw.synapse.terminal.EmitterTerminalPart;
import com.fiw.synapse.terminal.TerminalContent;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

import appeng.api.parts.IPartItem;
import appeng.api.parts.PartHelper;
import appeng.api.stacks.AEItemKey;
import appeng.api.util.AEColor;
import appeng.core.definitions.AEItems;
import appeng.core.definitions.AEParts;

/** Hardening round 12: two players in one menu, replaced blocks and part menu lifecycle/guards. */
final class HardeningPermissionsTests {
	private static final BlockPos KEEPER = new BlockPos(2, 1, 2);
	private static final BlockPos QUEUE = new BlockPos(2, 2, 1);
	private static final BlockPos CABLE2 = new BlockPos(2, 1, 2);
	private static final AEItemKey IRON = AEItemKey.of(Items.IRON_INGOT);
	private static final AEItemKey DIAMOND = AEItemKey.of(Items.DIAMOND);

	private HardeningPermissionsTests() {
	}

	/** Breaking and replacing a Stock Keeper or Crafting Queue invalidates old menus and drops upgrades without duping. */
	static void replacedBlockAndCardDupe(GameTestHelper helper) {
		helper.setBlock(KEEPER, StockContent.block.get());
		helper.setBlock(QUEUE, CraftingQueueContent.block.get());
		StockKeeperBlockEntity oldKeeper = StockKeeperBlockEntity.class.cast(helper.getBlockEntity(KEEPER));
		CraftingQueueBlockEntity oldQueue = CraftingQueueBlockEntity.class.cast(helper.getBlockEntity(QUEUE));
		oldKeeper.setRuleKey(0, IRON);
		oldKeeper.getUpgrades().setItemDirect(0, AEItems.SPEED_CARD.stack(1));
		oldKeeper.getUpgrades().setItemDirect(1, AEItems.SPEED_CARD.stack(1));

		var playerA = new MenuGuardTests.Viewer(helper, "PlayerA");
		var keeperMenu = playerA.open(oldKeeper.createMenu(1, playerA.getInventory(), playerA));
		var queueMenu = oldQueue.createMenu(2, playerA.getInventory(), playerA);
		check(helper, keeperMenu.stillValid(playerA) && queueMenu.stillValid(playerA), "initial menus invalid");

		// Player B breaks both blocks and immediately places new ones at the exact same positions.
		BlockPos absKeeper = helper.absolutePos(KEEPER);
		BlockPos absQueue = helper.absolutePos(QUEUE);
		helper.getLevel().removeBlock(absKeeper, false);
		helper.setBlock(KEEPER, StockContent.block.get());
		helper.getLevel().removeBlock(absQueue, false);
		helper.setBlock(QUEUE, CraftingQueueContent.block.get());

		check(helper, oldKeeper.getUpgrades().getStackInSlot(0).isEmpty()
				&& oldKeeper.getUpgrades().getStackInSlot(1).isEmpty(),
				"broken Stock Keeper kept Speed Cards in upgrades after preRemoveSideEffects");
		check(helper, !keeperMenu.stillValid(playerA), "old StockKeeperMenu stayed valid after block replacement");
		check(helper, !queueMenu.stillValid(playerA), "old CraftingQueueMenu stayed valid after block replacement");

		new StockRulePayload(1, 0, StockRulePayload.Field.TARGET, 999, IRON).apply(playerA);
		check(helper, oldKeeper.rules().target(0) != 999, "stale StockRulePayload edited replaced Stock Keeper");
		playerA.open(queueMenu);
		CraftingQueueActionPayload.clear(2).apply(playerA);
		helper.succeed();
	}

	/** Two players in one Stock Keeper: a stale edit from player A cannot land on the new item player B put in row 0. */
	static void stockKeeperStaleRowEdit(GameTestHelper helper) {
		helper.setBlock(KEEPER, StockContent.block.get());
		StockKeeperBlockEntity keeper = StockKeeperBlockEntity.class.cast(helper.getBlockEntity(KEEPER));
		keeper.setRuleKey(0, IRON);
		var playerA = new MenuGuardTests.Viewer(helper, "PlayerA");
		var playerB = new MenuGuardTests.Viewer(helper, "PlayerB");
		playerA.open(keeper.createMenu(1, playerA.getInventory(), playerA));
		playerB.open(keeper.createMenu(2, playerB.getInventory(), playerB));

		// Player B replaces row 0 (Iron -> Diamond) before Player A's packet arrives.
		keeper.setRuleKey(0, DIAMOND);
		int defaultTarget = keeper.rules().target(0);
		new StockRulePayload(1, 0, StockRulePayload.Field.TARGET, 12, IRON).apply(playerA);
		new StockRulePayload(1, 0, StockRulePayload.Field.VOID, 1, IRON).apply(playerA);
		new StockRulePayload(1, 0, StockRulePayload.Field.MAX, 16, Optional.empty()).apply(playerA);
		check(helper, keeper.rules().target(0) == defaultTarget
				&& !keeper.rules().options(0).voidExtra()
				&& keeper.rules().options(0).max() == 0,
				"stale or keyless StockRulePayload mutated Diamond rule");

		// A fresh edit naming Diamond succeeds.
		new StockRulePayload(2, 0, StockRulePayload.Field.TARGET, 32, DIAMOND).apply(playerB);
		check(helper, keeper.rules().target(0) == 32, "matching StockRulePayload was refused");
		helper.succeed();
	}

	/** Part menus enforce Security Station trust/lockdown, reach, spectator and same-tick part removal. */
	@SuppressWarnings("unchecked")
	static void partMenusReachRemoveSpectatorGuard(GameTestHelper helper) {
		SecurityNetwork.build(helper, AEParts.TERMINAL.get());
		var owner = new MenuGuardTests.Viewer(helper, "Owner");
		var friend = new MenuGuardTests.Viewer(helper, "Friend");
		SecurityStationBlockEntity station = station(helper, STATION, owner);

		ServerLevel level = helper.getLevel();
		BlockPos cable2 = helper.absolutePos(CABLE2);
		PartHelper.setPart(level, cable2, null, owner, AEParts.GLASS_CABLE.item(AEColor.TRANSPARENT));
		var importBus = (RuleImportBusPart) PartHelper.setPart(level, cable2, Direction.SOUTH, owner,
				(IPartItem<?>) BusContent.importBus.get());
		var plane = (HarvestPlanePart) PartHelper.setPart(level, cable2, Direction.UP, owner,
				(IPartItem<?>) FarmingContent.plane.get());
		var emitter = (AnalogLevelEmitterPart) PartHelper.setPart(level, cable2, Direction.WEST, owner,
				(IPartItem<?>) EmitterContent.item.get());
		var watchdog = (CraftingWatchdogPart) PartHelper.setPart(level, cable2, Direction.EAST, owner,
				(IPartItem<?>) WatchdogContent.item.get());
		var emitterTerm = (EmitterTerminalPart) PartHelper.setPart(level, cable2, Direction.DOWN, owner,
				(IPartItem<?>) TerminalContent.emitterTerminal.get());
		var community = (CommunityTerminalPart) PartHelper.setPart(level, helper.absolutePos(CABLE), Direction.UP,
				owner, (IPartItem<?>) CommunityContent.item.get());

		helper.startSequence()
				.thenIdle(BOOT_TICKS)
				.thenExecute(() -> {
					var guard = GuardRules.guardOf(station.getActionableNode());
					check(helper, guard != null && GuardRules.guardOf(importBus.getActionableNode()) == guard,
							"import bus is not on the guarded network");
					station.addTrusted(friend.getUUID(), friend.getGameProfile().getName());
					var busMenu = new RuleBusMenu(BusContent.menu.get(), 1, friend.getInventory(), importBus);
					var planeMenu = new HarvestPlaneMenu(FarmingContent.menu.get(), 2, friend.getInventory(), plane);
					var emitterMenu = new AnalogLevelEmitterMenu(EmitterContent.menu.get(), 3, friend.getInventory(),
							emitter);
					var watchdogMenu = new CraftingWatchdogMenu(WatchdogContent.menu.get(), 4, friend.getInventory(),
							watchdog);
					var termMenu = new EmitterTerminalMenu(TerminalContent.emitterMenu.get(), 5, friend.getInventory(),
							emitterTerm);
					var commMenu = new CommunityTerminalMenu(CommunityContent.menu.get(), 6, friend.getInventory(),
							community);
					var commLog = new CommunityLogMenu(CommunityContent.logMenu.get(), 7, friend.getInventory(),
							community);
					check(helper, busMenu.stillValid(friend) && planeMenu.stillValid(friend)
							&& emitterMenu.stillValid(friend) && watchdogMenu.stillValid(friend)
							&& termMenu.stillValid(friend) && commMenu.stillValid(friend)
							&& commLog.stillValid(friend), "trusted friend menus should be valid");

					// 1. Revoke trust: every non-community part menu must immediately become invalid and reject edits.
					var ownerStation = owner.open(station.createMenu(10, owner.getInventory(), owner));
					new StationPayloads.Change(10, false, friend.getUUID()).apply(owner);
					check(helper, !busMenu.stillValid(friend), "RuleBusMenu stayed valid after trust removal");
					check(helper, !planeMenu.stillValid(friend), "HarvestPlaneMenu stayed valid after trust removal");
					check(helper, !emitterMenu.stillValid(friend),
							"AnalogLevelEmitterMenu stayed valid after trust removal");
					check(helper, !watchdogMenu.stillValid(friend),
							"CraftingWatchdogMenu stayed valid after trust removal");
					check(helper, !termMenu.stillValid(friend), "EmitterTerminalMenu stayed valid after trust removal");
					friend.open(busMenu);
					new RuleBusPayload(1, RuleBusPayload.Op.BOUND_ON).apply(friend);
					check(helper, !importBus.boundEnabled(), "revoked player toggled RuleBus priority bound");
					friend.open(termMenu);
					new EmitterEditPayload(5, EmitterEditPayload.Op.RENAME,
							List.of(new PartTarget(level.dimension(), cable2, Direction.WEST)),
							"Hijacked", 0, 0).apply(friend);
					check(helper, emitter.getCustomName() == null, "revoked player renamed emitter");

					// 2. Lockdown: Community Terminal & Community Log must also become invalid immediately.
					station.addTrusted(friend.getUUID(), friend.getGameProfile().getName());
					owner.open(ownerStation);
					new StationPayloads.SetLockdown(10, true).apply(owner);
					check(helper, !commMenu.stillValid(friend), "CommunityTerminalMenu stayed valid in lockdown");
					check(helper, !commLog.stillValid(friend), "CommunityLogMenu stayed valid in lockdown");
					new StationPayloads.SetLockdown(10, false).apply(owner);

					// 3. Walk out of reach: every part menu must return stillValid == false.
					Vec3 near = friend.position();
					friend.setPos(near.add(50, 0, 0));
					check(helper, !busMenu.stillValid(friend), "RuleBusMenu stayed valid 50 blocks away");
					check(helper, !planeMenu.stillValid(friend), "HarvestPlaneMenu stayed valid 50 blocks away");
					check(helper, !commMenu.stillValid(friend), "CommunityTerminalMenu stayed valid 50 blocks away");
					check(helper, !commLog.stillValid(friend), "CommunityLogMenu stayed valid 50 blocks away");
					friend.open(busMenu);
					new RuleBusPayload(1, RuleBusPayload.Op.BOUND_ON).apply(friend);
					check(helper, !importBus.boundEnabled(), "far player toggled RuleBus priority bound");
					friend.setPos(near);

					// 4. Spectator: every part menu must return stillValid == false.
					friend.spectator = true;
					check(helper, !busMenu.stillValid(friend), "RuleBusMenu stayed valid for spectator");
					check(helper, !planeMenu.stillValid(friend), "HarvestPlaneMenu stayed valid for spectator");
					check(helper, !commMenu.stillValid(friend), "CommunityTerminalMenu stayed valid for spectator");
					check(helper, !commLog.stillValid(friend), "CommunityLogMenu stayed valid for spectator");
					friend.spectator = false;

					// 5. Same-tick part removal (before broadcastChanges runs): menus must immediately be invalid.
					PartHelper.getPartHost(level, cable2).removePartFromSide(Direction.SOUTH);
					PartHelper.getPartHost(level, cable2).removePartFromSide(Direction.UP);
					PartHelper.getPartHost(level, helper.absolutePos(CABLE)).removePartFromSide(Direction.UP);
					check(helper, !busMenu.stillValid(friend), "RuleBusMenu stayed valid after part removal");
					check(helper, !planeMenu.stillValid(friend), "HarvestPlaneMenu stayed valid after part removal");
					check(helper, !commMenu.stillValid(friend),
							"CommunityTerminalMenu stayed valid after part removal");
					check(helper, !commLog.stillValid(friend), "CommunityLogMenu stayed valid after part removal");
				})
				.thenSucceed();
	}
}
