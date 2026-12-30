package com.fiw.synapse.neoforge.gametest;

import static com.fiw.synapse.neoforge.gametest.AutomationNetwork.check;
import static com.fiw.synapse.neoforge.gametest.SecurityNetwork.BOOT_TICKS;
import static com.fiw.synapse.neoforge.gametest.SecurityNetwork.STATION;
import static com.fiw.synapse.neoforge.gametest.SecurityNetwork.station;

import com.fiw.synapse.admin.FeatureToggleManager;
import com.fiw.synapse.bus.BusContent;
import com.fiw.synapse.bus.RuleBusMenu;
import com.fiw.synapse.bus.RuleImportBusPart;
import com.fiw.synapse.community.CommunityContent;
import com.fiw.synapse.community.CommunityTerminalMenu;
import com.fiw.synapse.community.CommunityTerminalPart;
import com.fiw.synapse.core.admin.FeatureId;
import com.fiw.synapse.farming.FarmingContent;
import com.fiw.synapse.farming.HarvestPlaneMenu;
import com.fiw.synapse.farming.HarvestPlanePart;
import com.fiw.synapse.filter.FilterContent;
import com.fiw.synapse.filter.RuleFilterMenu;
import com.fiw.synapse.holo.HoloContent;
import com.fiw.synapse.holo.HoloTerminalBlockEntity;
import com.fiw.synapse.security.SecurityStationBlockEntity;
import com.fiw.synapse.stock.StockContent;
import com.fiw.synapse.stock.StockKeeperBlockEntity;
import com.fiw.synapse.stock.StockKeeperMenu;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

import appeng.api.config.Actionable;
import appeng.api.networking.security.IActionSource;
import appeng.api.parts.IPartItem;
import appeng.api.parts.PartHelper;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.GenericStack;
import appeng.api.util.AEColor;
import appeng.blockentity.storage.DriveBlockEntity;
import appeng.core.definitions.AEBlocks;
import appeng.core.definitions.AEItems;
import appeng.core.definitions.AEParts;
import appeng.core.network.serverbound.InventoryActionPacket;
import appeng.core.network.serverbound.SwapSlotsPacket;
import appeng.helpers.InventoryAction;
import appeng.menu.SlotSemantics;
import appeng.menu.me.common.MEStorageMenu;

/** Hardening round 20: AE2 menu packets on our menus and ME Holo Terminal reach/spectator/toggle guards. */
final class HardeningRound20MenuTests {
	private static final BlockPos CABLE2 = new BlockPos(2, 1, 2);
	private static final BlockPos KEEPER = new BlockPos(2, 2, 1);
	private static final AEItemKey IRON = AEItemKey.of(Items.IRON_INGOT);
	private static final AEItemKey GOLD = AEItemKey.of(Items.GOLD_INGOT);

	private HardeningRound20MenuTests() {
	}

	/** AE2 InventoryActionPacket and SwapSlotsPacket cannot steal upgrades after trust is revoked or crash on bad slots. */
	@SuppressWarnings("unchecked")
	static void ae2PacketsUpgradeTheft(GameTestHelper helper) {
		SecurityNetwork.build(helper, AEParts.TERMINAL.get());
		var owner = new MenuGuardTests.Viewer(helper, "Owner20");
		var friend = new MenuGuardTests.Viewer(helper, "Friend20");
		SecurityStationBlockEntity station = station(helper, STATION, owner);

		ServerLevel level = helper.getLevel();
		BlockPos cable2 = helper.absolutePos(CABLE2);
		PartHelper.setPart(level, cable2, null, owner, AEParts.GLASS_CABLE.item(AEColor.TRANSPARENT));
		var importBus = (RuleImportBusPart) PartHelper.setPart(level, cable2, Direction.SOUTH, owner,
				(IPartItem<?>) BusContent.importBus.get());
		var plane = (HarvestPlanePart) PartHelper.setPart(level, cable2, Direction.UP, owner,
				(IPartItem<?>) FarmingContent.plane.get());
		helper.setBlock(KEEPER, StockContent.block.get());
		StockKeeperBlockEntity keeper = StockKeeperBlockEntity.class.cast(helper.getBlockEntity(KEEPER));
		keeper.node().setOwningPlayer(owner);

		importBus.getUpgrades().setItemDirect(0, new ItemStack(FilterContent.item.get()));
		importBus.getUpgrades().setItemDirect(1, AEItems.SPEED_CARD.stack(1));
		plane.getUpgrades().setItemDirect(0, new ItemStack(FarmingContent.cropHarvesterModule.get()));
		plane.getUpgrades().setItemDirect(1, new ItemStack(FarmingContent.rangeCard.get()));
		keeper.getUpgrades().setItemDirect(0, AEItems.SPEED_CARD.stack(1));

		helper.startSequence()
				.thenIdle(BOOT_TICKS)
				.thenExecute(() -> {
					station.addTrusted(friend.getUUID(), friend.getGameProfile().getName());
					var busMenu = new RuleBusMenu(BusContent.menu.get(), 1, friend.getInventory(), importBus);
					var planeMenu = new HarvestPlaneMenu(FarmingContent.menu.get(), 2, friend.getInventory(), plane);
					var keeperMenu = (StockKeeperMenu) keeper.createMenu(3, friend.getInventory(), friend);
					check(helper, busMenu.stillValid(friend) && planeMenu.stillValid(friend)
							&& keeperMenu.stillValid(friend), "initial menus should be valid");

					// Owner revokes friend's trust while all three menus are still open.
					station.removeTrusted(friend.getUUID());

					friend.open(busMenu);
					int busUpgradeSlot = busMenu.getSlots(SlotSemantics.UPGRADE).getFirst().index;
					int busPlayerSlot = busMenu.getSlots(SlotSemantics.PLAYER_INVENTORY).getFirst().index;
					new InventoryActionPacket(InventoryAction.MOVE_REGION, busUpgradeSlot, 0).handleOnServer(friend);
					new SwapSlotsPacket(busUpgradeSlot, busPlayerSlot).handleOnServer(friend);
					check(helper, !importBus.getUpgrades().getStackInSlot(0).isEmpty()
							&& !importBus.getUpgrades().getStackInSlot(1).isEmpty(),
							"revoked player stole Rule Import Bus upgrades via AE2 packets");
					checkSwapSafe(helper, friend, "RuleBusMenu");

					friend.open(planeMenu);
					int planeUpgradeSlot = planeMenu.getSlots(SlotSemantics.UPGRADE).getFirst().index;
					int planePlayerSlot = planeMenu.getSlots(SlotSemantics.PLAYER_INVENTORY).getFirst().index;
					new InventoryActionPacket(InventoryAction.MOVE_REGION, planeUpgradeSlot, 0).handleOnServer(friend);
					new SwapSlotsPacket(planeUpgradeSlot, planePlayerSlot).handleOnServer(friend);
					check(helper, !plane.getUpgrades().getStackInSlot(0).isEmpty()
							&& !plane.getUpgrades().getStackInSlot(1).isEmpty(),
							"revoked player stole Harvesting Plane modules via AE2 packets");
					checkSwapSafe(helper, friend, "HarvestPlaneMenu");

					friend.open(keeperMenu);
					int keeperUpgradeSlot = keeperMenu.getSlots(SlotSemantics.UPGRADE).getFirst().index;
					int keeperPlayerSlot = keeperMenu.getSlots(SlotSemantics.PLAYER_INVENTORY).getFirst().index;
					new SwapSlotsPacket(keeperUpgradeSlot, keeperPlayerSlot).handleOnServer(friend);
					check(helper, !keeper.getUpgrades().getStackInSlot(0).isEmpty(),
							"revoked player stole Stock Keeper Speed Card via SwapSlotsPacket");
					checkSwapSafe(helper, friend, "StockKeeperMenu");
				})
				.thenSucceed();
	}

	/** AE2 packets cannot deposit through a locked-down Community Terminal or edit a spectator's Rule Filter picker. */
	@SuppressWarnings("unchecked")
	static void ae2PacketsCommunityAndHeld(GameTestHelper helper) {
		var owner = new MenuGuardTests.Viewer(helper, "CommOwner20");
		var visitor = new MenuGuardTests.Viewer(helper, "CommVisitor20");
		var terminal = SecurityNetwork.build(helper, (IPartItem<CommunityTerminalPart>) CommunityContent.item.get(),
				owner);
		SecurityStationBlockEntity station = station(helper, STATION, owner);

		helper.startSequence()
				.thenIdle(BOOT_TICKS)
				.thenExecute(() -> {
					terminal.publicConfig().setStack(0, new GenericStack(GOLD, 1));
					var commMenu = visitor.open(new CommunityTerminalMenu(CommunityContent.menu.get(), 1,
							visitor.getInventory(), terminal));
					commMenu.broadcastChanges();
					visitor.getInventory().setItem(9, new ItemStack(Items.GOLD_INGOT, 16));
					int playerInvSlot = commMenu.getSlots(SlotSemantics.PLAYER_INVENTORY).getFirst().index;

					station.setLockdown(true);
					new InventoryActionPacket(InventoryAction.MOVE_REGION, playerInvSlot, 0).handleOnServer(visitor);
					check(helper, SecurityNetwork.stored(helper, terminal, GOLD) == 0
							&& visitor.getInventory().countItem(Items.GOLD_INGOT) == 16,
							"locked-down visitor deposited gold via InventoryActionPacket(MOVE_REGION)");
					checkSwapSafe(helper, visitor, "CommunityTerminalMenu");

					visitor.getInventory().selected = 0;
					visitor.getInventory().setItem(0, new ItemStack(FilterContent.item.get()));
					var filterMenu = visitor.open(new RuleFilterMenu(2, visitor.getInventory()));
					visitor.spectator = true;
					new InventoryActionPacket(InventoryAction.SET_FILTER, 0, new ItemStack(Items.DIAMOND))
							.handleOnServer(visitor);
					filterMenu.setCarried(new ItemStack(Items.IRON_INGOT));
					filterMenu.clicked(0, 0, ClickType.PICKUP, visitor);
					check(helper, filterMenu.pickerItem().isEmpty(),
							"spectator mutated RuleFilterMenu picker slot: " + filterMenu.pickerItem());
					checkSwapSafe(helper, visitor, "RuleFilterMenu");
				})
				.thenSucceed();
	}

	/** ME Holo Terminal enforces reach, spectator and admin toggle on its open MEStorageMenu. */
	static void holoTerminalReachAndToggle(GameTestHelper helper) {
		BlockPos cell = new BlockPos(0, 1, 1);
		BlockPos drivePos = new BlockPos(1, 1, 1);
		BlockPos holoPos = new BlockPos(2, 1, 1);
		helper.setBlock(cell, AEBlocks.CREATIVE_ENERGY_CELL.block());
		helper.setBlock(drivePos, AEBlocks.DRIVE.block());
		DriveBlockEntity.class.cast(helper.getBlockEntity(drivePos)).getInternalInventory()
				.setItemDirect(0, AEItems.ITEM_CELL_64K.stack());
		helper.setBlock(holoPos, HoloContent.block.get());

		var viewer = new MenuGuardTests.Viewer(helper, "HoloViewer20");
		Vec3 near = Vec3.atCenterOf(helper.absolutePos(holoPos)).add(0, 1, 0);
		viewer.setPos(near);

		helper.startSequence()
				.thenIdle(BOOT_TICKS)
				.thenExecute(() -> {
					HoloTerminalBlockEntity terminal = HoloTerminalBlockEntity.class.cast(helper.getBlockEntity(holoPos));
					var storage = terminal.node().getGrid().getStorageService().getInventory();
					storage.insert(IRON, 64, Actionable.MODULATE, IActionSource.empty());

					var menu = new HoloTestMenu(viewer, terminal);
					viewer.open(menu);
					menu.broadcastChanges();
					check(helper, menu.stillValid(viewer), "nearby Holo Terminal menu should be valid");

					// 1. Walk 50 blocks away: same-tick extract & deposit must fail, broadcastChanges invalidates menu.
					viewer.setPos(near.add(50, 0, 0));
					viewer.getInventory().setItem(9, new ItemStack(Items.GOLD_INGOT, 8));
					int invSlot = menu.getSlots(SlotSemantics.PLAYER_INVENTORY).getFirst().index;
					menu.click(viewer, IRON, InventoryAction.SHIFT_CLICK);
					check(helper, viewer.getInventory().countItem(Items.IRON_INGOT) == 0,
							"player extracted iron from Holo Terminal 50 blocks away");
					new InventoryActionPacket(InventoryAction.MOVE_REGION, invSlot, 0).handleOnServer(viewer);
					check(helper, viewer.getInventory().countItem(Items.GOLD_INGOT) == 8,
							"player deposited gold into Holo Terminal 50 blocks away");
					menu.broadcastChanges();
					check(helper, !menu.stillValid(viewer), "Holo Terminal menu stayed valid 50 blocks away");

					// 2. Back in range as spectator: extract must fail and broadcastChanges invalidates menu.
					viewer.setPos(near);
					var specMenu = new HoloTestMenu(viewer, terminal);
					viewer.open(specMenu);
					specMenu.broadcastChanges();
					viewer.spectator = true;
					specMenu.click(viewer, IRON, InventoryAction.SHIFT_CLICK);
					check(helper, viewer.getInventory().countItem(Items.IRON_INGOT) == 0,
							"spectator extracted iron from Holo Terminal");
					specMenu.broadcastChanges();
					check(helper, !specMenu.stillValid(viewer), "Holo Terminal menu stayed valid for spectator");
					viewer.spectator = false;

					// 3. Admin disables holo_terminal: open menu becomes invalid on broadcastChanges.
					var toggleMenu = new HoloTestMenu(viewer, terminal);
					viewer.open(toggleMenu);
					toggleMenu.broadcastChanges();
					check(helper, toggleMenu.stillValid(viewer), "fresh Holo Terminal menu should be valid");
					FeatureToggleManager.setEnabled(FeatureId.HOLO_TERMINAL.id(), false);
					try {
						toggleMenu.click(viewer, IRON, InventoryAction.SHIFT_CLICK);
						check(helper, viewer.getInventory().countItem(Items.IRON_INGOT) == 0,
								"player extracted iron from disabled Holo Terminal");
						toggleMenu.broadcastChanges();
						check(helper, !toggleMenu.stillValid(viewer),
								"Holo Terminal menu stayed valid after admin disabled holo_terminal");
					} finally {
						FeatureToggleManager.setEnabled(FeatureId.HOLO_TERMINAL.id(), true);
					}
				})
				.thenSucceed();
	}

	private static void checkSwapSafe(GameTestHelper helper, ServerPlayer player, String name) {
		try {
			new SwapSlotsPacket(-1, 999).handleOnServer(player);
		} catch (RuntimeException e) {
			check(helper, false, name + " threw on out-of-range SwapSlotsPacket: " + e);
		}
	}

	private static final class HoloTestMenu extends MEStorageMenu {
		HoloTestMenu(ServerPlayer player, HoloTerminalBlockEntity terminal) {
			super(MEStorageMenu.TYPE, 1, player.getInventory(), terminal);
		}

		void click(ServerPlayer player, AEItemKey key, InventoryAction action) {
			handleNetworkInteraction(player, key, action);
		}
	}
}
