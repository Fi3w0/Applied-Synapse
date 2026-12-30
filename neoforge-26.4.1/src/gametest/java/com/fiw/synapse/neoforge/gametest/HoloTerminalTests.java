package com.fiw.synapse.neoforge.gametest;

import static com.fiw.synapse.neoforge.gametest.StockKeeperTests.check;

import com.fiw.synapse.AppliedSynapse;
import com.fiw.synapse.holo.HoloContent;
import com.fiw.synapse.holo.HoloTerminalBlock;
import com.fiw.synapse.holo.HoloTerminalBlockEntity;
import com.fiw.synapse.security.MenuGuard;
import com.fiw.synapse.security.SecurityContent;
import com.fiw.synapse.security.SecurityStationBlockEntity;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

import appeng.api.config.Actionable;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEItemKey;
import appeng.blockentity.storage.DriveBlockEntity;
import appeng.core.definitions.AEBlocks;
import appeng.core.definitions.AEItems;
import appeng.helpers.InventoryAction;
import appeng.menu.me.common.MEStorageMenu;

/** Server game tests for the ME Holo Terminal: powered network access, preview sync and security gating. */
final class HoloTerminalTests {
	private static final int BOOT_TICKS = 45;
	private static final AEItemKey IRON = AEItemKey.of(Items.IRON_INGOT);
	private static final AEItemKey GOLD = AEItemKey.of(Items.GOLD_INGOT);

	private HoloTerminalTests() {
	}

	/** On a powered network, Holo Terminal lights up, syncs top stored items and serves MEStorageMenu. */
	static void worksAsTerminalAndSyncsPreview(GameTestHelper helper) {
		BlockPos cell = new BlockPos(0, 1, 1);
		BlockPos drivePos = new BlockPos(1, 1, 1);
		BlockPos holoPos = new BlockPos(2, 1, 1);
		helper.setBlock(cell, AEBlocks.CREATIVE_ENERGY_CELL.block());
		helper.setBlock(drivePos, AEBlocks.DRIVE.block());
		helper.getBlockEntity(drivePos, DriveBlockEntity.class).getInternalInventory()
				.setItemDirect(0, AEItems.ITEM_CELL_64K.stack());
		helper.setBlock(holoPos, HoloContent.block.get());

		ServerPlayer player = SecurityNetwork.player(helper, "HoloUser");
		player.setPos(Vec3.atCenterOf(helper.absolutePos(holoPos)).add(0, 1, 0));
		helper.startSequence()
				.thenIdle(BOOT_TICKS)
				.thenExecute(() -> {
					HoloTerminalBlockEntity terminal = helper.getBlockEntity(holoPos, HoloTerminalBlockEntity.class);
					check(helper, terminal.node().isActive(), "holo terminal not active");
					check(helper, helper.getBlockState(holoPos).getValue(HoloTerminalBlock.POWERED),
							"holo terminal blockstate not powered");
					var storage = terminal.node().getGrid().getStorageService().getInventory();
					storage.insert(IRON, 128, Actionable.MODULATE, IActionSource.empty());
					storage.insert(GOLD, 32, Actionable.MODULATE, IActionSource.empty());
				})
				.thenIdle(25)
				.thenExecute(() -> {
					HoloTerminalBlockEntity terminal = helper.getBlockEntity(holoPos, HoloTerminalBlockEntity.class);
					check(helper, terminal.totalTypes() == 2, "expected 2 types, got " + terminal.totalTypes());
					check(helper, terminal.preview().size() == 2 && terminal.preview().getFirst().equals(IRON),
							"unexpected preview order: " + terminal.preview());
					HoloMenu menu = new HoloMenu(player, terminal);
					menu.broadcastChanges();
					menu.click(player, IRON, InventoryAction.SHIFT_CLICK);
					check(helper, player.getInventory().countItem(Items.IRON_INGOT) == 64,
							"expected 64 iron taken, got " + player.getInventory().countItem(Items.IRON_INGOT));
					check(helper, helper.getLevel().getServer().getRecipeManager()
							.byKey(ResourceKey.create(Registries.RECIPE, AppliedSynapse.id("holo_terminal")))
							.isPresent(), "holo_terminal recipe missing");
				})
				.thenSucceed();
	}

	/** Negative cases: unpowered terminal stays offline; guarded network blocks strangers and lockdown blocks trusted. */
	static void offlineAndGuardedDenied(GameTestHelper helper) {
		BlockPos offlinePos = new BlockPos(0, 1, 3);
		helper.setBlock(offlinePos, HoloContent.block.get());

		BlockPos cell = new BlockPos(0, 1, 1);
		BlockPos holoPos = new BlockPos(1, 1, 1);
		BlockPos stationPos = new BlockPos(2, 1, 1);
		ServerPlayer owner = SecurityNetwork.player(helper, "HoloOwner");
		ServerPlayer friend = SecurityNetwork.player(helper, "HoloFriend");
		ServerPlayer stranger = SecurityNetwork.player(helper, "HoloStranger");

		helper.setBlock(cell, AEBlocks.CREATIVE_ENERGY_CELL.block());
		helper.setBlock(holoPos, HoloContent.block.get());
		helper.setBlock(stationPos, SecurityContent.block.get());
		SecurityStationBlockEntity station = helper.getBlockEntity(stationPos, SecurityStationBlockEntity.class);
		station.placedBy(owner);
		station.addTrusted(friend.getUUID(), friend.getGameProfile().name());

		helper.startSequence()
				.thenIdle(BOOT_TICKS)
				.thenExecute(() -> {
					HoloTerminalBlockEntity offline = helper.getBlockEntity(offlinePos, HoloTerminalBlockEntity.class);
					check(helper, !offline.getLinkStatus().connected(), "offline holo terminal reported connected");
					check(helper, !helper.getBlockState(offlinePos).getValue(HoloTerminalBlock.POWERED),
							"offline holo terminal reported powered");
					check(helper, offline.preview().isEmpty(), "offline holo terminal had preview items");

					HoloTerminalBlockEntity guarded = helper.getBlockEntity(holoPos, HoloTerminalBlockEntity.class);
					MEStorageMenu strangerMenu = new MEStorageMenu(MEStorageMenu.TYPE, 1, stranger.getInventory(),
							guarded);
					MEStorageMenu friendMenu = new MEStorageMenu(MEStorageMenu.TYPE, 2, friend.getInventory(), guarded);
					MEStorageMenu ownerMenu = new MEStorageMenu(MEStorageMenu.TYPE, 3, owner.getInventory(), guarded);
					check(helper, !MenuGuard.mayOpen(stranger, strangerMenu), "stranger allowed on Holo Terminal");
					check(helper, MenuGuard.mayOpen(friend, friendMenu), "trusted player denied on Holo Terminal");
					check(helper, MenuGuard.mayOpen(owner, ownerMenu), "owner denied on Holo Terminal");

					station.setLockdown(true);
					check(helper, !MenuGuard.mayOpen(friend, friendMenu),
							"trusted player allowed on Holo Terminal during lockdown");
					check(helper, MenuGuard.mayOpen(owner, ownerMenu),
							"owner denied on Holo Terminal during lockdown");
				})
				.thenSucceed();
	}

	private static final class HoloMenu extends MEStorageMenu {
		HoloMenu(ServerPlayer player, HoloTerminalBlockEntity terminal) {
			super(MEStorageMenu.TYPE, 1, player.getInventory(), terminal);
		}

		void click(ServerPlayer player, AEItemKey key, InventoryAction action) {
			handleNetworkInteraction(player, key, action);
		}
	}
}
