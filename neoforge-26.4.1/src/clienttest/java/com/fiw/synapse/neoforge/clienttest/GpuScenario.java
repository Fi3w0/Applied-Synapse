package com.fiw.synapse.neoforge.clienttest;

import com.fiw.synapse.client.hud.HudSettings;
import com.fiw.synapse.client.ring.RingView;
import com.fiw.synapse.holo.HoloContent;
import com.fiw.synapse.holo.HoloTerminalBlock;
import com.fiw.synapse.holo.HoloTerminalBlockEntity;
import com.fiw.synapse.neoforge.clienttest.GpuMeter.State;
import com.fiw.synapse.pylon.PylonContent;
import com.fiw.synapse.ring.RingStatusPayload;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

import appeng.api.config.Actionable;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEItemKey;
import appeng.blockentity.storage.DriveBlockEntity;
import appeng.core.definitions.AEBlocks;
import appeng.core.definitions.AEItems;

/**
 * Logs what the HUD, holograms and moving machines add to a whole frame, on the graphics card and
 * on the render thread, as {@code GPU} lines. Only runs by name and never fails on a number.
 */
final class GpuScenario implements ClientScenario {
	/** Seven machines and a drive use the eight channels of a network without a controller. */
	private static final int MACHINES = 7;
	private static final BlockPos ROW = new BlockPos(40, 100, 0);

	@Override
	public String name() {
		return "gpu";
	}

	@Override
	public boolean inAll() {
		return false;
	}

	@Override
	public void run(TestClient test) {
		CyberHudScenario.wear(test);
		test.waitClient("the end of the start", () -> RingView.bootElapsed() < 0);
		test.waitTicks(200);
		RingStatusPayload worn = test.client(RingView::status);
		Runnable off = () -> RingView.receive(RingStatusPayload.REMOVED);
		var showAll = HudSettings.showAll;
		try (GpuMeter meter = new GpuMeter(test)) {
			meter.compare("HUD", new State("vanilla HUD, no ring", off), new State("ring HUD", () -> {
				HudSettings.showAll = () -> false;
				RingView.receive(worn);
			}), new State("ring HUD, everything open", () -> {
				HudSettings.showAll = () -> true;
				RingView.receive(worn);
			}));
			test.screenshot("hud_open");
			HudSettings.showAll = showAll;
			row(test, HoloContent.block.get());
			test.waitClient("the holograms", () -> test.minecraft.level.getBlockEntity(ROW.above())
					instanceof HoloTerminalBlockEntity holo && holo.preview().size() == 6);
			test.waitTicks(40);
			test.screenshot("holograms");
			meter.compare("seven holograms", new State("off", () -> {
				off.run();
				power(test, false);
			}), new State("on", () -> {
				off.run();
				power(test, true);
			}));
			row(test, PylonContent.block.get());
			test.waitTicks(40);
			test.screenshot("pylons");
			meter.compare("seven charging pylons", new State("removed", () -> {
				off.run();
				show(test, false);
			}), new State("running", () -> {
				off.run();
				show(test, true);
			}));
		} finally {
			HudSettings.showAll = showAll;
		}
	}

	private static void row(TestClient test, Block machine) {
		test.onServer(server -> {
			var level = server.overworld();
			for (int i = 0; i < MACHINES; i++) {
				level.setBlockAndUpdate(ROW.east(i), AEBlocks.CREATIVE_ENERGY_CELL.block().defaultBlockState());
				var state = machine.defaultBlockState();
				if (state.hasProperty(HoloTerminalBlock.FACING)) {
					state = state.setValue(HoloTerminalBlock.FACING, Direction.SOUTH);
				}
				level.setBlockAndUpdate(ROW.offset(i, 1, 0), state);
			}
			BlockPos drivePos = ROW.east(MACHINES);
			level.setBlockAndUpdate(drivePos, AEBlocks.DRIVE.block().defaultBlockState());
			level.setBlockAndUpdate(ROW.offset(3, 0, 5), Blocks.STONE.defaultBlockState());
			var player = PartRig.player(server);
			player.teleportTo(level, ROW.getX() + 3.5, ROW.getY() + 1, ROW.getZ() + 5.5, java.util.Set.of(), 180, 0,
					true);
			((DriveBlockEntity) level.getBlockEntity(drivePos)).getInternalInventory().setItemDirect(0,
					AEItems.ITEM_CELL_64K.stack());
		});
		if (machine != HoloContent.block.get()) {
			return;
		}
		test.waitServer("a powered row", server -> server.overworld().getBlockEntity(ROW.above())
				instanceof HoloTerminalBlockEntity holo && holo.node().isActive());
		test.onServer(server -> {
			var holo = (HoloTerminalBlockEntity) server.overworld().getBlockEntity(ROW.above());
			for (var item : java.util.List.of(Items.DIAMOND, Items.TNT, Items.EMERALD, Items.GOLD_BLOCK,
					Items.BOOKSHELF, Items.IRON_INGOT)) {
				holo.getInventory().insert(AEItemKey.of(item), 500, Actionable.MODULATE, IActionSource.empty());
			}
		});
	}

	private static void power(TestClient test, boolean on) {
		var level = test.minecraft.level;
		for (int i = 0; i < MACHINES; i++) {
			var pos = ROW.offset(i, 1, 0);
			var state = level.getBlockState(pos);
			if (state.hasProperty(HoloTerminalBlock.POWERED) && state.getValue(HoloTerminalBlock.POWERED) != on) {
				level.setBlock(pos, state.setValue(HoloTerminalBlock.POWERED, on), Block.UPDATE_ALL);
			}
		}
	}

	/** Turns the player away from the row, or back to it. */
	private static void show(TestClient test, boolean shown) {
		test.minecraft.player.setYRot(shown ? 180 : 0);
		test.minecraft.player.yRotO = test.minecraft.player.getYRot();
	}
}
