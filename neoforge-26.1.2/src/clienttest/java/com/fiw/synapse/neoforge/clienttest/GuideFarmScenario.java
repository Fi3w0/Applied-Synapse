package com.fiw.synapse.neoforge.clienttest;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.util.List;

import com.fiw.synapse.farming.FarmingContent;
import com.fiw.synapse.farming.HarvestPlanePart;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Vec3i;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;

import appeng.api.config.Actionable;
import appeng.api.networking.security.IActionSource;
import appeng.api.parts.PartHelper;
import appeng.api.stacks.AEItemKey;
import appeng.api.util.AEColor;
import appeng.blockentity.storage.DriveBlockEntity;
import appeng.core.definitions.AEBlocks;
import appeng.core.definitions.AEItems;
import appeng.core.definitions.AEParts;
import appeng.parts.automation.ExportBusPart;
import appeng.parts.automation.FormationPlanePart;

/**
 * The tree farm of the guidebook's page: builds it, writes it as the page's 3D scene to
 * {@code tree_farm.snbt} in the game directory, and checks that it fells and plants again.
 */
final class GuideFarmScenario implements ClientScenario {
	/** The scene's lower corner, in the ground; the farm stands one block higher. */
	private static final BlockPos CORNER = new BlockPos(0, -61, 0);
	private static final Vec3i SIZE = new Vec3i(5, 2, 3);
	private static final BlockPos TREE = CORNER.offset(1, 1, 1);
	private static final int SAPLINGS = 16;
	/** An oak has at most this many logs unless it is a big one; three trees need two saplings of the network. */
	private static final int THREE_TREES = 19;

	@Override
	public String name() {
		return "guide_farm";
	}

	@Override
	public boolean inAll() {
		return false;
	}

	@Override
	public void run(TestClient test) {
		CyberHudScenario.command(test, "gamerule minecraft:advance_time false", "time set noon");
		test.onServer(GuideFarmScenario::build);
		test.waitServer("the farm online", server -> plane(server).isActive() && planter(server).isActive());
		test.waitTicks(20);
		test.onServer(server -> export(server, test.minecraft.gameDirectory.toPath().resolve("tree_farm.snbt")));
		test.onServer(server -> plane(server).getMainNode().getGrid().getStorageService().getInventory()
				.insert(AEItemKey.of(Items.OAK_SAPLING), SAPLINGS, Actionable.MODULATE, IActionSource.empty()));
		for (int goal = 1; goal <= THREE_TREES; goal += 3) {
			int logs = goal;
			test.waitServer(goal + " logs", server -> plane(server).getMainNode().getGrid().getStorageService()
					.getInventory().getAvailableStacks().get(AEItemKey.of(Items.OAK_LOG)) >= logs);
		}
		test.waitServer("a new sapling", server -> !server.overworld().getBlockState(TREE).isAir());
		test.screenshot("running");
	}

	private static HarvestPlanePart plane(MinecraftServer server) {
		return (HarvestPlanePart) PartHelper.getPart(server.overworld(), TREE.south(), Direction.NORTH);
	}

	private static FormationPlanePart planter(MinecraftServer server) {
		return (FormationPlanePart) PartHelper.getPart(server.overworld(), TREE.north(), Direction.SOUTH);
	}

	private static BlockPos at(int x, int z) {
		return CORNER.offset(x, 1, z);
	}

	private static void build(MinecraftServer server) {
		ServerLevel level = server.overworld();
		// The farm's own cables; the west end goes on to the main network.
		for (BlockPos pos : List.of(at(0, 2), at(1, 2), at(2, 2), at(3, 2), at(3, 1))) {
			TreeFarmScenario.cable(level, pos, AEColor.CYAN);
		}
		// The planting network.
		for (BlockPos pos : List.of(at(1, 0), at(2, 0), at(3, 0), at(4, 0), at(4, 1))) {
			TreeFarmScenario.cable(level, pos, AEColor.PURPLE);
		}
		HarvestPlanePart plane = TreeFarmScenario.part(level, at(1, 2), Direction.NORTH,
				FarmingContent.plane.get().asItem());
		plane.getUpgrades().addItems(new ItemStack(FarmingContent.treeFellerModule.get()));
		for (int card = 0; card < 4; card++) {
			plane.getUpgrades().addItems(AEItems.SPEED_CARD.stack());
		}
		FormationPlanePart planter = TreeFarmScenario.part(level, at(1, 0), Direction.SOUTH,
				AEParts.FORMATION_PLANE.asItem());
		planter.getConfig().setStack(0, TreeFarmScenario.one(Items.OAK_SAPLING));
		TreeFarmScenario.part(level, at(3, 1), Direction.NORTH, AEParts.QUARTZ_FIBER.asItem());
		ExportBusPart export = TreeFarmScenario.part(level, at(3, 2), Direction.EAST, AEParts.EXPORT_BUS.asItem());
		export.getConfig().setStack(0, TreeFarmScenario.one(Items.OAK_SAPLING));
		level.setBlockAndUpdate(at(4, 2), AEBlocks.INTERFACE.block().defaultBlockState());
		// Lying down: one end looks at the tree, the other takes power from the cable.
		level.setBlockAndUpdate(at(2, 1), AEBlocks.GROWTH_ACCELERATOR.block().defaultBlockState()
				.setValue(BlockStateProperties.FACING, Direction.EAST));
		level.setBlockAndUpdate(TREE, Blocks.OAK_SAPLING.defaultBlockState());

		// The main network, outside the scene.
		TreeFarmScenario.cable(level, at(-1, 2), AEColor.CYAN);
		level.setBlockAndUpdate(at(-2, 2), AEBlocks.DRIVE.block().defaultBlockState());
		((DriveBlockEntity) level.getBlockEntity(at(-2, 2))).getInternalInventory()
				.setItemDirect(0, AEItems.ITEM_CELL_64K.stack());
		level.setBlockAndUpdate(at(-3, 2), AEBlocks.CREATIVE_ENERGY_CELL.block().defaultBlockState());
	}

	private static void export(MinecraftServer server, java.nio.file.Path file) {
		var scene = new StructureTemplate();
		scene.fillFromWorld(server.overworld(), CORNER, SIZE, false, List.of(Blocks.AIR));
		try {
			Files.writeString(file, NbtUtils.structureToSnbt(scene.save(new CompoundTag())) + "\n");
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}
	}
}
