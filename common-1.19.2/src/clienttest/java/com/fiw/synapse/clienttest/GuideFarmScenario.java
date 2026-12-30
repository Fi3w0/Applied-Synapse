package com.fiw.synapse.clienttest;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.util.List;

import com.fiw.synapse.farming.FarmingContent;
import com.fiw.synapse.farming.HarvestPlanePart;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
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
 * The tree farm of the guidebook's page: builds it, takes the picture the page shows (the guide has no 3D scenes on
 * this version), and checks that it fells and plants again.
 */
final class GuideFarmScenario implements ClientScenario {
	/** The lower corner, in the ground; the farm stands one block higher. */
	private static final BlockPos CORNER = new BlockPos(0, -61, 0);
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
		CyberHudScenario.command(test, "gamerule doDaylightCycle false", "time set noon",
				"gamerule doMobSpawning false");
		test.onServer(GuideFarmScenario::build);
		test.waitServer("the farm online", server -> plane(server).isActive() && planter(server).isActive());
		test.waitTicks(20);
		picture(test);
		CyberHudScenario.command(test, "gamerule randomTickSpeed 600");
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
		level.setBlockAndUpdate(TREE, Blocks.OAK_SAPLING.defaultBlockState());

		// The main network, outside the scene.
		TreeFarmScenario.cable(level, at(-1, 2), AEColor.CYAN);
		level.setBlockAndUpdate(at(-2, 2), AEBlocks.DRIVE.block().defaultBlockState());
		((DriveBlockEntity) level.getBlockEntity(at(-2, 2))).getInternalInventory()
				.setItemDirect(0, AEItems.ITEM_CELL_64K.stack());
		level.setBlockAndUpdate(at(-3, 2), AEBlocks.CREATIVE_ENERGY_CELL.block().defaultBlockState());
	}

	/** From behind the purple cable, over the farm, with the numbers of the page's list as name tags. */
	private static void picture(TestClient test) {
		number(test, 1, at(1, 2), 0.5, 1.15, 0.1);
		number(test, 2, at(1, 0), 0.5, 1.15, 0.9);
		number(test, 3, at(3, 2), 0.55, 1.2, 0.3);
		number(test, 4, at(4, 2), 0.5, 1.2, -0.15);
		number(test, 5, at(3, 1), 0.5, 0.85, 0);
		// Not in spectator mode: nothing grows near a spectator.
		test.client(() -> test.minecraft.gui.getChat().clearMessages(true));
		look(test, GameType.SPECTATOR, new Vec3(4.6, 2.1, -1.4), 42.6F, 38);
		test.screenshot("page");
		CyberHudScenario.command(test, "kill @e[type=area_effect_cloud]");
		look(test, GameType.CREATIVE, new Vec3(4.6, 1, -4), 42.6F, 20);
	}

	private static void look(TestClient test, GameType mode, Vec3 from, float yaw, float pitch) {
		test.onServer(server -> {
			var player = PartRig.player(server);
			player.setGameMode(mode);
			player.teleportTo(server.overworld(), CORNER.getX() + from.x, CORNER.getY() + from.y, CORNER.getZ() + from.z,
					yaw, pitch);
		});
		test.waitTicks(60);
	}

	private static void number(TestClient test, int number, BlockPos part, double east, double up, double south) {
		CyberHudScenario.command(test, "summon area_effect_cloud " + (part.getX() + east) + " " + (part.getY() + up - 1) + " "
				+ (part.getZ() + south) + " {Duration:20000,Radius:1f,Particle:\"block air\",CustomNameVisible:1b,CustomName:'\"" + number
				+ "\"'}");
	}
}
