package com.fiw.synapse.neoforge.clienttest;

import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;

import javax.imageio.ImageIO;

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
		CyberHudScenario.command(test, "time set noon", "gamerule minecraft:advance_time false", "weather clear");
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
			checkProjection(test);
			camera.shoot(new Vec3(2.2, 102.65, 2.7), TARGET, "angle");
			camera.shoot(new Vec3(0.5, 102.44, 5.45), TARGET, "five");
			camera.shoot(new Vec3(0.5, 103.5, 20.5), TARGET, "twenty");
			camera.look(FRONT, TARGET);
			// Items and letters are baked, so new textures and glyphs have to reach them.
			test.client(() -> test.minecraft.options.japaneseGlyphVariants().set(true));
			test.waitTicks(10);
			test.screenshot("glyphs");
			test.client(() -> test.minecraft.options.japaneseGlyphVariants().set(false));
			test.client(() -> test.minecraft.reloadResourcePacks());
			test.waitClient("reload", () -> test.minecraft.gui.overlay() == null);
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
			checkLockKeyhole(test);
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
			level.setBlockAndUpdate(pos, Blocks.CONCRETE.gray().defaultBlockState());
		}
		level.setBlockAndUpdate(DRIVE.below(), AEBlocks.CREATIVE_ENERGY_CELL.block().defaultBlockState());
		level.setBlockAndUpdate(DRIVE, AEBlocks.DRIVE.block().defaultBlockState());
		((DriveBlockEntity) level.getBlockEntity(DRIVE)).getInternalInventory().setItemDirect(0, AEItems.ITEM_CELL_64K.stack());
		level.setBlockAndUpdate(HOLO, HoloContent.block.get().defaultBlockState()
				.setValue(HoloTerminalBlock.FACING, Direction.SOUTH));
	}

	/** Confirm the translucent crystal and beam actually rendered (not skipped by a shader pipeline). */
	private static void checkProjection(TestClient test) {
		File file = new File(test.minecraft.gameDirectory, "screenshots/holo_look-front.png");
		try {
			BufferedImage img = ImageIO.read(file);
			int w = img.getWidth(), h = img.getHeight(), lit = 0;
			for (int y = (int) (h * 0.24); y < (int) (h * 0.39); y++) {
				for (int x = (int) (w * 0.46); x < (int) (w * 0.54); x++) {
					int rgb = img.getRGB(x, y);
					int r = (rgb >> 16) & 0xFF, g = (rgb >> 8) & 0xFF, b = rgb & 0xFF;
					// Violet, which neither the wall nor the light of a shader pack is.
					if (b - g >= 60 && r - g >= 25) {
						lit++;
					}
				}
			}
			test.check(lit >= 200, "hologram projection missing in front screenshot (" + lit + " core pixels)");
		} catch (IOException e) {
			throw new IllegalStateException(e);
		}
	}

	/** Confirm the lockdown padlock keyhole slit renders in front of the padlock body. */
	private static void checkLockKeyhole(TestClient test) {
		File file = new File(test.minecraft.gameDirectory, "screenshots/holo_look-locked.png");
		try {
			BufferedImage img = ImageIO.read(file);
			int w = img.getWidth(), h = img.getHeight(), dark = 0;
			int body = img.getRGB((int) (w * 0.48), (int) (h * 0.338));
			int bodySum = ((body >> 16) & 0xFF) + ((body >> 8) & 0xFF) + (body & 0xFF);
			for (int y = (int) (h * 0.33); y < (int) (h * 0.35); y++) {
				for (int x = (int) (w * 0.495); x < (int) (w * 0.505); x++) {
					int rgb = img.getRGB(x, y);
					int sum = ((rgb >> 16) & 0xFF) + ((rgb >> 8) & 0xFF) + (rgb & 0xFF);
					if (bodySum - sum >= 120) {
						dark++;
					}
				}
			}
			test.check(dark >= 20, "lockdown padlock keyhole slit missing (" + dark + " dark pixels)");
		} catch (IOException e) {
			throw new IllegalStateException(e);
		}
	}
}
