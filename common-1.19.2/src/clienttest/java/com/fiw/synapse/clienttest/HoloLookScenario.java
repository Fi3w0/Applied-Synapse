package com.fiw.synapse.clienttest;

import com.fiw.synapse.holo.HoloContent;
import com.fiw.synapse.holo.HoloTerminalBlock;
import com.fiw.synapse.holo.HoloTerminalBlockEntity;
import com.fiw.synapse.security.SecurityContent;
import com.fiw.synapse.security.SecurityStationBlockEntity;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

import appeng.api.config.Actionable;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEItemKey;
import appeng.blockentity.storage.DriveBlockEntity;
import appeng.core.definitions.AEBlocks;
import appeng.core.definitions.AEItems;

/** Pictures of the hologram: from the front and the side, far off, after a reload, at night, unfolding and locked. */
final class HoloLookScenario implements ClientScenario {
	private static final BlockPos HOLO = new BlockPos(0, 101, 0);
	private static final BlockPos DRIVE = HOLO.below();
	private static final Vec3 FRONT = new Vec3(0.5, 102.24, 3.22);
	private static final Vec3 TARGET = new Vec3(0.5, 101.61, 0.5);

	@Override
	public String name() {
		return "holo_look";
	}

	@Override
	public boolean inAll() {
		return false;
	}

	@Override
	public void run(TestClient test) {
		CyberHudScenario.command(test, "time set noon", "gamerule doDaylightCycle false", "weather clear");
		test.onServer(HoloLookScenario::build);
		test.waitServer("powered terminal", server -> server.overworld().getBlockEntity(HOLO)
				instanceof HoloTerminalBlockEntity holo && holo.node().isActive());
		test.onServer(server -> {
			var holo = (HoloTerminalBlockEntity) server.overworld().getBlockEntity(HOLO);
			int amount = 1024;
			for (Item item : new Item[] { Items.DIAMOND, Items.TNT, Items.EMERALD, Items.GOLD_BLOCK,
					Items.AMETHYST_SHARD, Items.BOOKSHELF, Items.IRON_INGOT }) {
				holo.getInventory().insert(AEItemKey.of(item), amount, Actionable.MODULATE, IActionSource.empty());
				amount /= 2;
			}
		});
		try (var camera = new LookCamera(test)) {
			camera.look(FRONT, TARGET);
			test.waitClient("six preview keys", () -> test.minecraft.level.getBlockEntity(HOLO)
					instanceof HoloTerminalBlockEntity holo && holo.preview().size() == 6);
			test.waitTicks(30);
			test.screenshot("front");
			int letters = ScannerScenario.brightCyanPixels(test, "holo_look-front", 0.4, 0, 0.6, 0.1);
			test.check(letters >= 100, "the title is dark, bright pixels " + letters);
			camera.shoot(new Vec3(2.2, 102.65, 2.7), TARGET, "angle");
			camera.shoot(new Vec3(0.5, 102.44, 5.45), TARGET, "five");
			camera.shoot(new Vec3(0.5, 103.5, 20.5), TARGET, "twenty");
			camera.look(FRONT, TARGET);
			// Items and letters are baked, so new textures and glyphs have to reach them.
			test.client(() -> test.minecraft.options.forceUnicodeFont().set(true));
			test.waitTicks(10);
			test.screenshot("glyphs");
			test.client(() -> test.minecraft.options.forceUnicodeFont().set(false));
			test.client(() -> test.minecraft.reloadResourcePacks());
			test.waitClient("reload", () -> test.minecraft.getOverlay() == null);
			test.waitTicks(30);
			test.screenshot("reloaded");
			CyberHudScenario.command(test, "time set midnight");
			camera.shoot(FRONT, TARGET, "night");
			CyberHudScenario.command(test, "time set noon");
			// Replay just the power bit to keep the same six keys while the projection opens.
			power(test, false);
			test.waitTicks(24);
			power(test, true);
			// screenshot waits seven ticks before grabbing the frame.
			test.screenshot("half");
			test.onServer(server -> {
				var level = server.overworld();
				level.setBlockAndUpdate(DRIVE.below().east(), SecurityContent.block.get().defaultBlockState());
				var station = (SecurityStationBlockEntity) level.getBlockEntity(DRIVE.below().east());
				station.placedBy(PartRig.player(server));
				station.setLockdown(true);
			});
			test.waitClient("lockdown", () -> test.minecraft.level.getBlockEntity(HOLO)
					instanceof HoloTerminalBlockEntity holo && holo.isLockdown());
			test.screenshot("locked");
		}
	}

	static void power(TestClient test, boolean on) {
		test.client(() -> {
			var level = test.minecraft.level;
			level.setBlockAndUpdate(HOLO, level.getBlockState(HOLO).setValue(HoloTerminalBlock.POWERED, on));
		});
	}

	static void build(MinecraftServer server) {
		var level = server.overworld();
		PartRig.player(server).setGameMode(GameType.SPECTATOR);
		for (var pos : BlockPos.betweenClosed(DRIVE.offset(-9, 0, -9), DRIVE.offset(9, 0, 7))) {
			level.setBlockAndUpdate(pos, Blocks.POLISHED_DEEPSLATE.defaultBlockState());
		}
		for (var pos : BlockPos.betweenClosed(DRIVE.offset(-9, 1, -4), DRIVE.offset(9, 6, -4))) {
			level.setBlockAndUpdate(pos, Blocks.GRAY_CONCRETE.defaultBlockState());
		}
		level.setBlockAndUpdate(DRIVE.below(), AEBlocks.CREATIVE_ENERGY_CELL.block().defaultBlockState());
		level.setBlockAndUpdate(DRIVE, AEBlocks.DRIVE.block().defaultBlockState());
		((DriveBlockEntity) level.getBlockEntity(DRIVE)).getInternalInventory().setItemDirect(0, AEItems.ITEM_CELL_64K.stack());
		level.setBlockAndUpdate(HOLO, HoloContent.block.get().defaultBlockState()
				.setValue(HoloTerminalBlock.FACING, Direction.SOUTH));
	}
}
