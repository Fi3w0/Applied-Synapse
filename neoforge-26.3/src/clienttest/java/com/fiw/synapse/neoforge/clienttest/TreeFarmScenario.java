package com.fiw.synapse.neoforge.clienttest;

import java.util.List;
import java.util.Set;

import com.fiw.synapse.farming.FarmingContent;
import com.fiw.synapse.farming.HarvestPlanePart;
import com.fiw.synapse.milestone.Milestone;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.AABB;

import appeng.api.config.Actionable;
import appeng.api.networking.security.IActionSource;
import appeng.api.parts.IPart;
import appeng.api.parts.IPartItem;
import appeng.api.parts.PartHelper;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.GenericStack;
import appeng.api.util.AEColor;
import appeng.blockentity.misc.InterfaceBlockEntity;
import appeng.blockentity.storage.DriveBlockEntity;
import appeng.core.definitions.AEBlocks;
import appeng.core.definitions.AEItems;
import appeng.core.definitions.AEParts;
import appeng.parts.automation.ExportBusPart;
import appeng.parts.automation.FormationPlanePart;

/**
 * Not a test of a feature: a world with a tree farm that plants itself again, for the owner to play in.
 * The Harvesting Planes sit on the farm's network. Its Export Bus pushes saplings into an Interface on a
 * second network, whose only storage is the Formation Planes. Never part of "all".
 */
final class TreeFarmScenario implements ClientScenario {
	/** The first air block above the superflat ground. */
	private static final int Y = -60;
	private static final int TREES = 6;
	private static final int STEP = 7;
	private static final int END = (TREES - 1) * STEP + 1;
	private static final int SAPLINGS = 64;
	/** The Interface between the farm's network and the planting network. */
	private static final BlockPos LINK = new BlockPos(END + 2, Y, 1);

	@Override
	public String name() {
		return "tree_farm";
	}

	@Override
	public boolean inAll() {
		return false;
	}

	@Override
	public void run(TestClient test) {
		CyberHudScenario.command(test, "gamerule minecraft:advance_weather false", "gamerule minecraft:spawn_mobs false",
				"time set day", "weather clear");
		test.onServer(TreeFarmScenario::build);
		test.waitServer("the planes online", server -> plane(server.overworld(), 0).isActive());
		test.onServer(TreeFarmScenario::fill);
		view(test, 17, Y + 7, 20, 180, 18);
		for (int tree = 0; tree < TREES; tree++) {
			int index = tree;
			test.waitServer("tree " + tree, server -> server.overworld().getBlockState(spot(index)).is(Blocks.OAK_LOG));
		}
		test.screenshot("grown");
		// Logs worth many trees: far more than the six that were planted first.
		for (int goal = 25; goal <= 200; goal += 25) {
			int logs = goal;
			test.waitServer(goal + " logs", server -> stored(server, Items.OAK_LOG) >= logs);
		}
		test.screenshot("many_trees");
		long left = test.server(server -> stored(server, Items.OAK_SAPLING) + waiting(server));
		test.check(left >= SAPLINGS, "the trees give fewer saplings than they cost: " + left + " left");
		test.waitServer("a clean floor", server -> server.overworld().getEntitiesOfClass(ItemEntity.class,
				new AABB(spot(0)).expandTowards(END, 0, 0).inflate(4), drop -> true).isEmpty());
		test.waitServer("the Timber advancement", server -> {
			var player = PartRig.player(server);
			var timber = server.getAdvancements().get(Milestone.TIMBER.id());
			return timber != null && player.getAdvancements().getOrStartProgress(timber).isDone();
		});
		view(test, 3.5, Y + 1, 6.5, 200, 5);
		test.screenshot("close");
		view(test, -3.5, Y, 6.5, 180, 15);
		test.screenshot("start");
	}

	private static void view(TestClient test, double x, double y, double z, float yaw, float pitch) {
		test.onServer(server -> {
			var player = PartRig.player(server);
			player.setGameMode(GameType.CREATIVE);
			player.getAbilities().flying = y > Y;
			player.onUpdateAbilities();
			player.teleportTo(server.overworld(), x, y, z, Set.of(), yaw, pitch, true);
		});
		test.waitTicks(40);
	}

	private static BlockPos spot(int tree) {
		return new BlockPos(tree * STEP, Y, 0);
	}

	private static HarvestPlanePart plane(ServerLevel level, int tree) {
		return (HarvestPlanePart) PartHelper.getPart(level, spot(tree).south(), Direction.NORTH);
	}

	private static long stored(MinecraftServer server, Item item) {
		var grid = plane(server.overworld(), 0).getMainNode().getGrid();
		return grid == null ? 0 : grid.getStorageService().getInventory().getAvailableStacks().get(AEItemKey.of(item));
	}

	private static void build(MinecraftServer server) {
		ServerLevel level = server.overworld();
		for (BlockPos pos : BlockPos.betweenClosed(-7, Y - 1, -4, END + 4, Y - 1, 8)) {
			level.setBlockAndUpdate(pos, Blocks.POLISHED_DEEPSLATE.defaultBlockState());
		}
		for (int x = -4; x <= END + 3; x += STEP) {
			level.setBlockAndUpdate(new BlockPos(x, Y - 1, 4), Blocks.SEA_LANTERN.defaultBlockState());
			level.setBlockAndUpdate(new BlockPos(x, Y - 1, -3), Blocks.SEA_LANTERN.defaultBlockState());
		}
		var owner = PartRig.player(server);
		for (int x = -2; x <= END; x++) {
			cable(level, new BlockPos(x, Y, 1), AEColor.CYAN);
			cable(level, new BlockPos(x, Y, -1), AEColor.PURPLE);
		}
		for (int tree = 0; tree < TREES; tree++) {
			BlockPos spot = spot(tree);
			level.setBlockAndUpdate(spot.below(), Blocks.DIRT.defaultBlockState());
			HarvestPlanePart plane = PartHelper.setPart(level, spot.south(), Direction.NORTH, owner, FarmingContent.plane.get());
			plane.getUpgrades().addItems(new ItemStack(FarmingContent.treeFellerModule.get()));
			for (int card = 0; card < 4; card++) {
				plane.getUpgrades().addItems(AEItems.SPEED_CARD.stack());
			}
			FormationPlanePart planter = part(level, spot.north(), Direction.SOUTH, AEParts.FORMATION_PLANE.asItem());
			planter.getConfig().setStack(0, one(Items.OAK_SAPLING));
			for (Direction side : List.of(Direction.EAST, Direction.WEST)) {
				BlockPos accelerator = spot.relative(side);
				level.setBlockAndUpdate(accelerator, AEBlocks.GROWTH_ACCELERATOR.block().defaultBlockState()
						.setValue(BlockStateProperties.FACING, Direction.UP));
				// Power comes in from under the floor.
				cable(level, accelerator.below(), AEColor.CYAN);
				cable(level, accelerator.below().south(), AEColor.CYAN);
			}
		}

		// The farm's own network: controller, power, storage and a terminal at the west end.
		BlockPos controller = new BlockPos(-3, Y, 1);
		level.setBlockAndUpdate(controller, AEBlocks.CONTROLLER.block().defaultBlockState());
		level.setBlockAndUpdate(controller.above(), AEBlocks.CREATIVE_ENERGY_CELL.block().defaultBlockState());
		level.setBlockAndUpdate(controller.west(), AEBlocks.DRIVE.block().defaultBlockState()
				.setValue(BlockStateProperties.FACING, Direction.SOUTH));
		DriveBlockEntity drive = (DriveBlockEntity) level.getBlockEntity(controller.west());
		for (int slot = 0; slot < 4; slot++) {
			drive.getInternalInventory().setItemDirect(slot, AEItems.ITEM_CELL_256K.stack());
		}
		cable(level, controller.south(), AEColor.CYAN);
		part(level, controller.south(), Direction.SOUTH, AEParts.CRAFTING_TERMINAL.asItem());

		// Saplings go over to the planting network at the east end. The Interface touches nothing of the farm's
		// network but the Export Bus, or both would be one; the fiber shares the power, not the channels.
		BlockPos corner = new BlockPos(END + 1, Y, 1);
		cable(level, corner, AEColor.CYAN);
		cable(level, corner.north(), AEColor.CYAN);
		cable(level, corner.north(2), AEColor.PURPLE);
		cable(level, corner.north(2).east(), AEColor.PURPLE);
		cable(level, corner.north().east(), AEColor.PURPLE);
		part(level, corner.north(), Direction.NORTH, AEParts.QUARTZ_FIBER.asItem());
		ExportBusPart export = part(level, corner, Direction.EAST, AEParts.EXPORT_BUS.asItem());
		export.getConfig().setStack(0, one(Items.OAK_SAPLING));
		level.setBlockAndUpdate(LINK, AEBlocks.INTERFACE.block().defaultBlockState());
	}

	/** The saplings that wait in the Interface for a free spot. */
	private static long waiting(MinecraftServer server) {
		var link = (InterfaceBlockEntity) server.overworld().getBlockEntity(LINK);
		long saplings = 0;
		for (int slot = 0; slot < link.getInterfaceLogic().getStorage().size(); slot++) {
			saplings += link.getInterfaceLogic().getStorage().getAmount(slot);
		}
		return saplings;
	}

	private static void fill(MinecraftServer server) {
		var storage = plane(server.overworld(), 0).getMainNode().getGrid().getStorageService().getInventory();
		storage.insert(AEItemKey.of(Items.OAK_SAPLING), SAPLINGS, Actionable.MODULATE, IActionSource.empty());
	}

	static GenericStack one(Item item) {
		return new GenericStack(AEItemKey.of(item), 1);
	}

	static void cable(ServerLevel level, BlockPos pos, AEColor color) {
		PartHelper.setPart(level, pos, null, null, AEParts.GLASS_CABLE.item(color));
	}

	@SuppressWarnings("unchecked")
	static <T extends IPart> T part(ServerLevel level, BlockPos pos, Direction side, Item item) {
		return (T) PartHelper.setPart(level, pos, side, null, (IPartItem<?>) item);
	}
}
