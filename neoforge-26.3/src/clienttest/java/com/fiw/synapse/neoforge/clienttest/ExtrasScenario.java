package com.fiw.synapse.neoforge.clienttest;

import java.util.Set;

import com.fiw.synapse.holo.HoloContent;
import com.fiw.synapse.holo.HoloTerminalBlock;
import com.fiw.synapse.holo.HoloTerminalBlockEntity;
import com.fiw.synapse.plush.PlushContent;
import com.fiw.synapse.plush.PufferfishPlushBlock;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;

import com.mojang.blaze3d.platform.InputConstants;

import appeng.api.config.Actionable;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEItemKey;
import appeng.blockentity.storage.DriveBlockEntity;
import appeng.client.gui.me.common.MEStorageScreen;
import appeng.core.definitions.AEBlocks;
import appeng.core.definitions.AEItems;

/**
 * Places the Fi3w0 Plush, Pufferfish Plush (deflated then puffed) and an active ME Holo Terminal
 * on a real network, screenshots the world models and floating hologram, puffs the pufferfish
 * with a real right-click and opens the Holo Terminal's MEStorageScreen.
 */
final class ExtrasScenario implements ClientScenario {
	private static final BlockPos BASE = new BlockPos(0, 100, 0);
	private static final BlockPos FI3W0 = BASE.west();
	private static final BlockPos PUFFER = BASE;
	private static final BlockPos HOLO = BASE.east();

	@Override
	public String name() {
		return "extras";
	}

	@Override
	public void run(TestClient test) {
		test.onServer(ExtrasScenario::build);
		test.waitServer("Holo Terminal active", server -> server.overworld()
				.getBlockEntity(HOLO) instanceof HoloTerminalBlockEntity holo && holo.node().isActive());
		test.onServer(ExtrasScenario::fill);
		test.waitServer("Holo Terminal powered with preview", server -> {
			if (!(server.overworld().getBlockEntity(HOLO) instanceof HoloTerminalBlockEntity holo)) {
				return false;
			}
			return server.overworld().getBlockState(HOLO).getValue(HoloTerminalBlock.POWERED)
					&& holo.preview().size() == 6;
		});
		test.waitTicks(20);
		test.input.move(1, 1);
		test.screenshot("showcase");

		// Look straight down into the Pufferfish Plush and right-click to puff it up.
		test.onServer(server -> PartRig.player(server).teleportTo(server.overworld(),
				PUFFER.getX() + 0.5, PUFFER.getY(), PUFFER.getZ() + 2.0, Set.of(), 180.0F, 47.0F, true));
		test.waitTicks(10);
		test.input.click(TestInput.RIGHT);
		test.waitServer("Pufferfish Plush puffed",
				server -> server.overworld().getBlockState(PUFFER).getValue(PufferfishPlushBlock.PUFFED));
		test.waitTicks(5);
		// Step back slightly so all three blocks stay nicely framed in the puffed screenshot.
		test.onServer(server -> PartRig.player(server).teleportTo(server.overworld(),
				PUFFER.getX() + 0.5, PUFFER.getY() + 0.2, PUFFER.getZ() + 3.0, Set.of(), 180.0F, 14.0F, true));
		test.waitTicks(5);
		test.screenshot("puffed");

		// Aim directly at the Holo Terminal hologram, right-click to open AE2's MEStorageScreen, verify and close.
		test.onServer(server -> PartRig.player(server).teleportTo(server.overworld(),
				HOLO.getX() + 0.5, HOLO.getY(), HOLO.getZ() + 2.2, Set.of(), 180.0F, 26.0F, true));
		test.waitTicks(10);
		test.input.click(TestInput.RIGHT);
		test.waitClient("Holo Terminal screen", () -> test.minecraft.gui.screen() instanceof MEStorageScreen<?>);
		test.waitTicks(10);
		ScreenChecks.insideWindow(test);
		test.screenshot("holo_screen");
		test.input.key(InputConstants.KEY_ESCAPE);
		test.waitClient("screen closed", () -> test.minecraft.gui.screen() == null);
	}

	private static void build(MinecraftServer server) {
		ServerLevel level = server.overworld();
		for (BlockPos pos : BlockPos.betweenClosed(BASE.offset(-3, -1, -3), BASE.offset(4, -1, 4))) {
			level.setBlockAndUpdate(pos, Blocks.SMOOTH_STONE.defaultBlockState());
		}
		level.setBlockAndUpdate(FI3W0, PlushContent.fi3w0Plush.get().defaultBlockState()
				.setValue(PufferfishPlushBlock.FACING, Direction.SOUTH));
		level.setBlockAndUpdate(PUFFER, PlushContent.pufferfishPlush.get().defaultBlockState()
				.setValue(PufferfishPlushBlock.FACING, Direction.SOUTH));

		level.setBlockAndUpdate(HOLO, HoloContent.block.get().defaultBlockState()
				.setValue(HoloTerminalBlock.FACING, Direction.SOUTH));
		level.setBlockAndUpdate(HOLO.north(), AEBlocks.DRIVE.block().defaultBlockState());
		level.setBlockAndUpdate(HOLO.north().east(), AEBlocks.CREATIVE_ENERGY_CELL.block().defaultBlockState());
		if (level.getBlockEntity(HOLO.north()) instanceof DriveBlockEntity drive) {
			drive.getInternalInventory().setItemDirect(0, AEItems.ITEM_CELL_64K.stack());
		}
		PartRig.player(server).teleportTo(level, PUFFER.getX() + 0.5, PUFFER.getY() + 0.2, PUFFER.getZ() + 3.0,
				Set.of(), 180.0F, 14.0F, true);
	}

	private static void fill(MinecraftServer server) {
		ServerLevel level = server.overworld();
		if (level.getBlockEntity(HOLO) instanceof HoloTerminalBlockEntity holo && holo.node().getGrid() != null) {
			var inv = holo.node().getGrid().getStorageService().getInventory();
			inv.insert(AEItemKey.of(Items.DIAMOND), 256, Actionable.MODULATE, IActionSource.empty());
			inv.insert(AEItemKey.of(Items.IRON_INGOT), 512, Actionable.MODULATE, IActionSource.empty());
			inv.insert(AEItemKey.of(Items.GOLD_INGOT), 128, Actionable.MODULATE, IActionSource.empty());
			inv.insert(AEItemKey.of(Items.EMERALD), 64, Actionable.MODULATE, IActionSource.empty());
			inv.insert(AEItemKey.of(Items.REDSTONE), 320, Actionable.MODULATE, IActionSource.empty());
			inv.insert(AEItemKey.of(Items.AMETHYST_SHARD), 96, Actionable.MODULATE, IActionSource.empty());
		}
	}
}
