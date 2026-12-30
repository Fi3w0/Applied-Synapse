package com.fiw.synapse.neoforge.gametest;

import java.util.List;

import static com.fiw.synapse.neoforge.gametest.StockKeeperTests.check;

import com.fiw.synapse.bus.BusContent;
import com.fiw.synapse.community.CommunityContent;
import com.fiw.synapse.community.CommunityTerminalPart;
import com.fiw.synapse.core.filter.Rule;
import com.fiw.synapse.core.filter.RuleKind;
import com.fiw.synapse.farming.FarmingContent;
import com.fiw.synapse.farming.HarvestPlanePart;
import com.fiw.synapse.holo.HoloContent;
import com.fiw.synapse.pylon.PylonContent;
import com.fiw.synapse.security.SecurityStationBlockEntity;
import com.fiw.synapse.stock.StockContent;
import com.fiw.synapse.stock.StockKeeperBlockEntity;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BaseContainerBlockEntity;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

import appeng.api.config.Actionable;
import appeng.api.crafting.PatternDetailsHelper;
import appeng.api.networking.IGrid;
import appeng.api.networking.security.IActionSource;
import appeng.api.parts.IPart;
import appeng.api.parts.IPartItem;
import appeng.api.parts.PartHelper;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.GenericStack;
import appeng.api.upgrades.IUpgradeableObject;
import appeng.api.util.AEColor;
import appeng.blockentity.crafting.PatternProviderBlockEntity;
import appeng.blockentity.storage.DriveBlockEntity;
import appeng.core.definitions.AEBlocks;
import appeng.core.definitions.AEItems;
import appeng.core.definitions.AEParts;
import appeng.parts.automation.ExportBusPart;
import appeng.parts.automation.ImportBusPart;
import appeng.parts.storagebus.StorageBusPart;

/**
 * A mid-size base for the performance report: a controller, three full drives with over a
 * thousand item types, about 150 cables and one of each working part of this mod, and eight full pattern providers.
 */
final class PerfBase {
	static final int BOOT_TICKS = 80;
	private static final BlockPos CONTROLLER = new BlockPos(0, 1, 0);
	private static final BlockPos ACCESS_POINT = new BlockPos(14, 1, 1);
	private static final int TYPES = 1200;

	final GameTestHelper helper;
	final StockKeeperBlockEntity keeper;
	final SecurityStationBlockEntity station;
	final IPart importBus;
	final IPart exportBus;
	final IPart storageBus;
	/** AE2's own, in front of the same chests, to compare with. */
	final ImportBusPart aeImportBus;
	final StorageBusPart aeStorageBus;
	final ExportBusPart aeExportBus;
	final HarvestPlanePart plane;
	final CommunityTerminalPart community;

	PerfBase(GameTestHelper helper, Player owner) {
		this.helper = helper;
		// The base is larger than the test's own area, and a device in a chunk that does not tick stays offline.
		for (int x = -16; x <= 32; x += 16) {
			for (int z = -16; z <= 32; z += 16) {
				var chunk = helper.getLevel().getChunkAt(helper.absolutePos(new BlockPos(x, 1, z))).getPos();
				helper.getLevel().setChunkForced(chunk.x, chunk.z, true);
			}
		}
		helper.setBlock(CONTROLLER, AEBlocks.CONTROLLER.block());
		helper.setBlock(CONTROLLER.above(), AEBlocks.CREATIVE_ENERGY_CELL.block());
		for (int x = 1; x <= 18; x++) {
			cable(new BlockPos(x, 1, 0));
		}
		for (int z = 1; z <= 22; z++) {
			cable(new BlockPos(0, 1, z));
		}
		for (int x = 0; x < 10; x++) {
			for (int z = 1; z <= 11; z++) {
				cable(new BlockPos(x, 1, -z));
			}
		}
		for (int x = 2; x <= 6; x += 2) {
			BlockPos drive = new BlockPos(x, 1, 1);
			// A drive takes no cable on its front, which faces north by default.
			helper.setBlock(drive, AEBlocks.DRIVE.block().defaultBlockState()
					.setValue(BlockStateProperties.FACING, Direction.SOUTH));
			var cells = DriveBlockEntity.class.cast(helper.getBlockEntity(drive)).getInternalInventory();
			for (int slot = 0; slot < cells.size(); slot++) {
				cells.setItemDirect(slot, AEItems.ITEM_CELL_64K.stack());
			}
		}
		helper.setBlock(new BlockPos(8, 1, 1), StockContent.block.get());
		keeper = StockKeeperBlockEntity.class.cast(helper.getBlockEntity(new BlockPos(8, 1, 1)));
		helper.setBlock(new BlockPos(10, 1, 1), HoloContent.block.get());
		// Its antenna side takes no cable either.
		helper.setBlock(ACCESS_POINT, AEBlocks.WIRELESS_ACCESS_POINT.block().defaultBlockState()
				.setValue(BlockStateProperties.FACING, Direction.SOUTH));
		helper.setBlock(new BlockPos(16, 1, 1), PylonContent.block.get());
		station = SecurityNetwork.station(helper, new BlockPos(12, 1, 1), owner);

		importBus = bus(2, BusContent.importBus.get(), false);
		exportBus = bus(4, BusContent.exportBus.get(), true);
		storageBus = bus(6, BusContent.storageBus.get(), true);
		aeImportBus = (ImportBusPart) bus(-4, AEParts.IMPORT_BUS.get(), false);
		aeImportBus.getConfig().setStack(0, new GenericStack(AEItemKey.of(Items.COAL_ORE), 1));
		aeStorageBus = (StorageBusPart) bus(-6, AEParts.STORAGE_BUS.get(), true);
		aeExportBus = (ExportBusPart) bus(-8, AEParts.EXPORT_BUS.get(), false);
		aeExportBus.getConfig().setStack(0, new GenericStack(AEItemKey.of(Items.COBBLESTONE), 1));
		plane = PartHelper.setPart(helper.getLevel(), helper.absolutePos(new BlockPos(0, 1, 18)), Direction.WEST, null,
				FarmingContent.plane.get());
		plane.getUpgrades().addItems(new ItemStack(FarmingContent.cropHarvesterModule.get()));
		plane.getUpgrades().addItems(new ItemStack(FarmingContent.treeFellerModule.get()));
		for (int card = 0; card < 4; card++) {
			plane.getUpgrades().addItems(new ItemStack(FarmingContent.rangeCard.get()));
		}
		community = (CommunityTerminalPart) PartHelper.setPart(helper.getLevel(),
				helper.absolutePos(new BlockPos(0, 1, 8)), Direction.WEST, null,
				(IPartItem<?>) CommunityContent.item.get());
		providers();
		for (int x = -9; x <= -1; x++) {
			for (int z = 14; z <= 22; z++) {
				helper.setBlock(new BlockPos(x, 0, z), Blocks.SOUL_SAND);
				helper.setBlock(new BlockPos(x, 1, z), Blocks.NETHER_WART);
			}
		}
	}

	/** On a side of the controller of their own, since each takes a channel. */
	private void providers() {
		var plank = AEItemKey.of(Items.OAK_PLANKS);
		for (int i = 0; i < 8; i++) {
			BlockPos pos = new BlockPos(-1 - i, 1, 0);
			helper.setBlock(pos, AEBlocks.PATTERN_PROVIDER.block());
			var patterns = PatternProviderBlockEntity.class.cast(helper.getBlockEntity(pos)).getLogic().getPatternInv();
			for (int slot = 0; slot < patterns.size(); slot++) {
				patterns.setItemDirect(slot, PatternDetailsHelper.encodeProcessingPattern(
						List.of(new GenericStack(plank, slot + 1)),
						List.of(new GenericStack(AEItemKey.of(Items.STICK), i + 1))));
			}
		}
	}

	private void cable(BlockPos pos) {
		PartHelper.setPart(helper.getLevel(), helper.absolutePos(pos), null, null,
				AEParts.GLASS_CABLE.item(AEColor.TRANSPARENT));
	}

	/** A bus on the west side of the cable, facing a chest full of cobblestone or mixed items. */
	private <T extends IPart> IPart bus(int z, IPartItem<T> item, boolean mixed) {
		BlockPos chest = new BlockPos(-1, 1, z);
		helper.setBlock(chest, Blocks.CHEST);
		var slots = BaseContainerBlockEntity.class.cast(helper.getBlockEntity(chest));
		for (int slot = 0; slot < slots.getContainerSize(); slot++) {
			Item in = mixed ? BuiltInRegistries.ITEM.byId(100 + slot) : Items.COBBLESTONE;
			slots.setItem(slot, new ItemStack(in, Math.min(64, in.getDefaultMaxStackSize())));
		}
		T part = PartHelper.setPart(helper.getLevel(), helper.absolutePos(new BlockPos(0, 1, z)), Direction.WEST, null,
				item);
		check(helper, part != null, "a bus was not placed");
		((IUpgradeableObject) part).getUpgrades().addItems(BusNetwork.filterCard(false,
				Rule.of(RuleKind.TAG, "#c:ores & !#c:ores/coal", true),
				Rule.of(RuleKind.MOD, "minecraft", mixed)));
		return part;
	}

	/** The chest in front of the bus at this place, emptied or with a stack of cobblestone in its first slot. */
	void refill(int z, boolean cobblestone) {
		var chest = chest(z);
		chest.clearContent();
		if (cobblestone) {
			chest.setItem(0, new ItemStack(Items.COBBLESTONE, 64));
		}
	}

	/** The chest in front of the bus at this place. */
	BaseContainerBlockEntity chest(int z) {
		return BaseContainerBlockEntity.class.cast(helper.getBlockEntity(new BlockPos(-1, 1, z)));
	}

	IGrid grid() {
		check(helper, keeper.node().isActive(), "the base is not online");
		return keeper.node().getGrid();
	}

	/** Stores {@value #TYPES} item types with different amounts. */
	void fill() {
		var storage = grid().getStorageService().getInventory();
		int types = 0;
		for (Item item : BuiltInRegistries.ITEM) {
			AEItemKey key = AEItemKey.of(new ItemStack(item));
			if (key != null && types < TYPES && storage.insert(key, 10 + types % 500, Actionable.MODULATE,
					IActionSource.empty()) > 0) {
				types++;
			}
		}
		check(helper, types == TYPES, "only stored " + types + " types");
	}

	BlockPos accessPoint() {
		return helper.absolutePos(ACCESS_POINT);
	}
}
