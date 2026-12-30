package com.fiw.synapse.neoforge.gametest;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import com.fiw.synapse.census.CensusCollector;
import com.fiw.synapse.core.census.CensusReport;
import com.fiw.synapse.core.census.CensusSort;
import com.fiw.synapse.core.census.NetworkEntry;
import com.fiw.synapse.stock.StockContent;
import com.fiw.synapse.stock.StockKeeperBlockEntity;
import com.mojang.authlib.GameProfile;
import com.mojang.brigadier.exceptions.CommandSyntaxException;

import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.permissions.PermissionSet;
import net.minecraft.server.players.NameAndId;
import net.minecraft.world.item.Items;

import appeng.api.config.Actionable;
import appeng.api.features.IPlayerRegistry;
import appeng.api.networking.IGrid;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEItemKey;
import appeng.blockentity.storage.DriveBlockEntity;
import appeng.core.definitions.AEBlocks;
import appeng.core.definitions.AEItems;
import appeng.me.Grid;

/** Game tests for the {@code /synapse census} admin command on a real server and AE2 network. */
final class CensusCommandTests {
	private static final BlockPos CELL_POS = new BlockPos(0, 1, 1);
	private static final BlockPos DRIVE_POS = new BlockPos(1, 1, 1);
	private static final BlockPos KEEPER_POS = new BlockPos(2, 1, 1);
	private static final BlockPos CPU_POS = new BlockPos(3, 1, 1);

	/** Positive case: census reports network size, stored item types, CPUs, owner and busiest devices. */
	static void reportsNetworkMetricsAndRunsCommand(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		GameProfile ownerProfile = new GameProfile(UUID.randomUUID(), "CensusOwner");
		level.getServer().services().nameToIdCache().add(new NameAndId(ownerProfile));
		int ownerId = IPlayerRegistry.getMapping(level.getServer()).getPlayerId(ownerProfile);

		helper.setBlock(CELL_POS, AEBlocks.CREATIVE_ENERGY_CELL.block());
		helper.setBlock(DRIVE_POS, AEBlocks.DRIVE.block());
		helper.setBlock(KEEPER_POS, StockContent.block.get());
		helper.setBlock(CPU_POS, AEBlocks.CRAFTING_STORAGE_64K.block());

		DriveBlockEntity drive = helper.getBlockEntity(DRIVE_POS, DriveBlockEntity.class);
		drive.getInternalInventory().setItemDirect(0, AEItems.ITEM_CELL_64K.stack());
		drive.getMainNode().setOwningPlayerId(ownerId);
		StockKeeperBlockEntity keeper = helper.getBlockEntity(KEEPER_POS, StockKeeperBlockEntity.class);
		keeper.setRuleItem(0, AEItemKey.of(Items.IRON_INGOT));

		helper.startSequence()
				.thenIdle(60)
				.thenExecute(() -> {
					IGrid rawGrid = keeper.node().getGrid();
					check(helper, rawGrid instanceof Grid && keeper.node().isActive(), "grid not active");
					Grid grid = (Grid) rawGrid;
					IActionSource src = IActionSource.ofMachine(keeper);
					grid.getStorageService().getInventory()
							.insert(AEItemKey.of(Items.IRON_INGOT), 32, Actionable.MODULATE, src);
					grid.getStorageService().getInventory()
							.insert(AEItemKey.of(Items.GOLD_INGOT), 16, Actionable.MODULATE, src);
				})
				.thenIdle(5)
				.thenExecute(() -> {
					Grid grid = (Grid) keeper.node().getGrid();
					int serial = grid.getSerialNumber();

					CensusReport report = CensusCollector.collect(level.getServer(), CensusSort.SIZE, 100);
					check(helper, report.totalNetworks() >= 1, "expected at least one network");
					// Look in every network: other game tests run at the same time and may outrank this one.
					NetworkEntry match = CensusCollector.entries(level.getServer()).stream()
							.filter(entry -> entry.serial() == serial)
							.findFirst()
							.orElse(null);
					check(helper, match != null, "test network #" + serial + " missing from census");
					check(helper, match.nodes() >= 4, "expected >= 4 nodes, got " + match.nodes());
					check(helper, match.itemTypes() >= 2, "expected >= 2 item types, got " + match.itemTypes());
					check(helper, match.cpus() >= 1, "expected >= 1 CPU, got " + match.cpus());
					check(helper, "CensusOwner".equals(match.owner()), "wrong owner: " + match.owner());
					check(helper, !match.busiestDevices().isEmpty(), "expected ticking device in busiest list");

					// Execute /synapse census through the real Brigadier dispatcher as an admin.
					List<Component> messages = new ArrayList<>();
					CommandSourceStack admin = TestCommands.operator(level, messages);
					int result = TestCommands.run(level, "synapse census", admin);
					check(helper, result >= 1, "command returned " + result);
					check(helper, messages.stream().anyMatch(m -> m.getString().contains("ME Network Census")),
							"missing census header in output: " + messages);

					// Sort + limit variant shows at most one network row.
					List<Component> limited = new ArrayList<>();
					CommandSourceStack adminLimited = TestCommands.operator(level, limited);
					TestCommands.run(level, "synapse census types 1", adminLimited);
					long entryRows = limited.stream()
							.filter(m -> m.getString().startsWith("#"))
							.count();
					check(helper, entryRows == 1, "expected 1 network row with limit 1, got " + entryRows);
				})
				.thenSucceed();
	}

	/** Negative case: a non-admin command source cannot run {@code /synapse census}. */
	static void rejectsNonAdminCaller(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		List<Component> messages = new ArrayList<>();
		CommandSourceStack playerSource = TestCommands.source(level, PermissionSet.NO_PERMISSIONS, messages);

		boolean rejected = false;
		try {
			level.getServer().getCommands().getDispatcher().execute("synapse census", playerSource);
		} catch (CommandSyntaxException expected) {
			rejected = true;
		}
		check(helper, rejected, "non-admin caller was allowed to execute /synapse census");
		check(helper, messages.isEmpty(), "non-admin caller received census output: " + messages);
		helper.succeed();
	}

	private static void check(GameTestHelper helper, boolean condition, String message) {
		helper.assertTrue(condition, Component.literal(message));
	}

	private CensusCommandTests() {
	}
}
