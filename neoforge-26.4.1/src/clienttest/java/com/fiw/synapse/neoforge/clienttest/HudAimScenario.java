package com.fiw.synapse.neoforge.clienttest;

import static com.fiw.synapse.neoforge.clienttest.CyberHudScenario.command;

import java.util.Set;

import com.fiw.synapse.client.integration.NetworkMapView;
import com.fiw.synapse.client.ring.RingView;
import com.fiw.synapse.core.integration.NetworkMarkerKind;
import com.fiw.synapse.farming.FarmingContent;
import com.fiw.synapse.farming.HarvestPlanePart;
import com.fiw.synapse.ring.AimPayload;
import com.fiw.synapse.ring.AimPayload.Kind;

import net.minecraft.client.AttackIndicatorStatus;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;

import appeng.api.parts.IPartItem;
import appeng.api.parts.PartHelper;
import appeng.api.util.AEColor;
import appeng.core.definitions.AEBlocks;
import appeng.core.definitions.AEParts;

/** The crosshair of a worn ring on everything it tells apart: blocks, mobs, weapons and network devices. */
final class HudAimScenario implements ClientScenario {
	private static final BlockPos TARGET = new BlockPos(0, 101, 1);

	@Override
	public String name() {
		return "hud_aims";
	}

	@Override
	public void run(TestClient test) {
		CyberHudScenario.wear(test);
		test.client(() -> test.minecraft.gui.hud.getChat().clearMessages(true));
		command(test, "gamerule minecraft:show_advancement_messages false", "gamerule minecraft:random_tick_speed 0",
				"kill @e[type=!player]");
		test.onServer(server -> PartRig.player(server).teleportTo(server.overworld(), 0.5, 100, 3.5, Set.of(), 180, 5,
				true));
		test.waitClient("the end of the start", () -> RingView.bootElapsed() < 0);
		plain(test);
		devices(test);
	}

	private static void plain(TestClient test) {
		test.screenshot("none");
		slot(test, 1);
		block(test, Blocks.IRON_ORE);
		test.screenshot("good");
		block(test, Blocks.OBSIDIAN);
		test.screenshot("bad");
		test.input.holdButton(TestInput.LEFT, true);
		test.waitTicks(170);
		test.screenshot("breaking");
		test.input.holdButton(TestInput.LEFT, false);
		slot(test, 4);
		block(test, Blocks.DIRT);
		test.screenshot("place");
		block(test, Blocks.CHEST);
		test.screenshot("use");
		block(test, Blocks.AIR);
		slot(test, 0);
		command(test, "summon minecraft:slime 0.5 100.6 1.0 {NoAI:1b,Size:1,Tags:[\"aim\"]}");
		test.client(() -> test.minecraft.options.attackIndicator().set(AttackIndicatorStatus.CROSSHAIR));
		test.waitTicks(40);
		test.check(test.client(() -> test.minecraft.crosshairPickEntity != null), "no slime under the crosshair");
		test.screenshot("mob");
		command(test, "attribute @s minecraft:attack_speed base set 2.75", "effect give @e[tag=aim] minecraft:resistance 60 4 true");
		test.input.click(TestInput.LEFT);
		test.waitTicks(10);
		test.screenshot("charging");
		command(test, "attribute @s minecraft:attack_speed base set 4", "give @s minecraft:arrow 5");
		slot(test, 2);
		test.input.holdButton(TestInput.RIGHT, true);
		test.screenshot("drawing");
		test.waitTicks(25);
		test.screenshot("drawn");
		// Another slot puts the bow away without a shot.
		slot(test, 1);
		test.input.holdButton(TestInput.RIGHT, false);
		// Into the void: a killed slime would leave small ones here.
		command(test, "tp @e[tag=aim] ~ -200 ~");
	}

	private static void devices(TestClient test) {
		block(test, AEBlocks.DRIVE.block());
		aim(test, Kind.NO_POWER);
		test.screenshot("device_no_power");
		block(test, AEBlocks.CREATIVE_ENERGY_CELL.block(), TARGET.below());
		aim(test, Kind.ONLINE);
		test.screenshot("device_online");
		// Nine more devices are too many for a network without a controller.
		for (BlockPos pos : BlockPos.betweenClosed(TARGET.offset(-3, -1, -1), TARGET.offset(-1, -1, 1))) {
			block(test, AEBlocks.INTERFACE.block(), pos.immutable());
		}
		aim(test, Kind.NO_CHANNEL);
		test.screenshot("device_no_channel");
		command(test, "fill -3 100 0 -1 100 2 minecraft:air");
		aim(test, Kind.ONLINE);
		test.client(() -> RingView.receive(new AimPayload(TARGET, Kind.CRAFTING)));
		test.screenshot("crafting");
		block(test, Blocks.AIR);
		part(test, AEParts.CRAFTING_TERMINAL.asItem());
		aim(test, Kind.ONLINE);
		test.screenshot("terminal");
		part(test, FarmingContent.plane.get().asItem());
		aim(test, Kind.ONLINE);
		test.screenshot("ours");
		crop(test);
		problem(test);
	}

	private static void crop(TestClient test) {
		command(test, "fill 0 101 -1 0 101 1 minecraft:air");
		block(test, Blocks.FARMLAND, TARGET.below());
		// Tall enough to look at, not ripe.
		test.onServer(server -> server.overworld().setBlockAndUpdate(TARGET,
				Blocks.WHEAT.defaultBlockState().setValue(CropBlock.AGE, 6)));
		test.onServer(server -> {
			ServerLevel level = server.overworld();
			BlockPos cable = TARGET.west();
			for (BlockPos pos : new BlockPos[] { cable, cable.below(), cable.below().north(), cable.below().north(2),
					cable.below().north(3) }) {
				PartHelper.setPart(level, pos, null, null, AEParts.GLASS_CABLE.item(AEColor.TRANSPARENT));
			}
			for (int x = -1; x <= 0; x++) {
				PartHelper.setPart(level, new BlockPos(x, 100, -2), null, null,
						AEParts.GLASS_CABLE.item(AEColor.TRANSPARENT));
			}
			HarvestPlanePart plane = PartHelper.setPart(level, cable, Direction.EAST, null, FarmingContent.plane.get());
			plane.getUpgrades().addItems(new ItemStack(FarmingContent.cropHarvesterModule.get()));
		});
		aim(test, Kind.HARVEST);
		test.screenshot("harvest");
	}

	/** The server marks problems on the map it sends once a second; this marks the target the same way. */
	private static void problem(TestClient test) {
		block(test, AEBlocks.CONTROLLER.block());
		test.onServer(server -> {
			ServerLevel level = server.overworld();
			PartHelper.setPart(level, TARGET.north(), null, null, AEParts.GLASS_CABLE.item(AEColor.TRANSPARENT));
			PartHelper.setPart(level, TARGET.north(2), null, null, AEParts.GLASS_CABLE.item(AEColor.TRANSPARENT));
			PartHelper.setPart(level, TARGET.north(3), null, null, AEParts.GLASS_CABLE.item(AEColor.TRANSPARENT));
			// Nine devices behind one glass cable, more than its eight channels, away from the ring's own.
			PartHelper.setPart(level, TARGET.east(), null, null, AEParts.GLASS_CABLE.item(AEColor.TRANSPARENT));
			for (int i = 0; i < 9; i++) {
				level.setBlockAndUpdate(TARGET.offset(2 + i % 3, i / 3, 0), AEBlocks.INTERFACE.block().defaultBlockState());
			}
		});
		test.waitClient("a problem on the map", () -> NetworkMapView.current().markers().stream()
				.anyMatch(marker -> marker.kind() == NetworkMarkerKind.PROBLEM));
		var marker = test.client(() -> NetworkMapView.current().markers().stream()
				.filter(found -> found.kind() == NetworkMarkerKind.PROBLEM).findFirst().orElseThrow());
		BlockPos found = new BlockPos(marker.x(), marker.y(), marker.z());
		block(test, Blocks.STONE, found.offset(0, -2, 2));
		test.onServer(server -> PartRig.player(server).teleportTo(server.overworld(), found.getX() + 0.5,
				found.getY() - 1, found.getZ() + 2.5, Set.of(), 180, 0, true));
		test.waitTicks(10);
		test.screenshot("problem");
	}

	private static void aim(TestClient test, Kind kind) {
		test.waitClient("the crosshair on " + kind, () -> RingView.aim().kind() == kind
				&& RingView.aim().pos().equals(TARGET));
	}

	private static void slot(TestClient test, int slot) {
		test.client(() -> test.minecraft.player.getInventory().setSelectedSlot(slot));
		test.waitTicks(30);
	}

	private static void block(TestClient test, Block block) {
		block(test, block, TARGET);
	}

	private static void block(TestClient test, Block block, BlockPos pos) {
		test.onServer(server -> server.overworld().setBlockAndUpdate(pos, block.defaultBlockState()));
		test.waitTicks(3);
	}

	/** On a cable just behind the target, facing the player. */
	private static void part(TestClient test, Item part) {
		test.onServer(server -> place(server, part));
		test.waitTicks(3);
	}

	private static void place(MinecraftServer server, Item part) {
		ServerLevel level = server.overworld();
		level.setBlockAndUpdate(TARGET, Blocks.AIR.defaultBlockState());
		PartHelper.setPart(level, TARGET, null, null, AEParts.GLASS_CABLE.item(AEColor.TRANSPARENT));
		PartHelper.setPart(level, TARGET, Direction.SOUTH, null, (IPartItem<?>) part);
	}
}
