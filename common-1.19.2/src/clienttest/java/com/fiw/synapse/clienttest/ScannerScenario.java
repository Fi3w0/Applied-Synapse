package com.fiw.synapse.clienttest;


import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;

import javax.imageio.ImageIO;

import com.fiw.synapse.grid.GridLink;
import com.fiw.synapse.scanner.NetworkScannerItem;
import com.fiw.synapse.scanner.ScannerContent;

import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;

import appeng.api.config.Actionable;
import appeng.api.parts.PartHelper;
import appeng.api.util.AEColor;
import appeng.core.definitions.AEBlocks;
import appeng.core.definitions.AEParts;

/**
 * Nine ME Interfaces on a network without a controller, so none gets a channel, half of them
 * behind a stone wall. The player holds a linked, charged Network Scanner: the screenshot shows
 * bright red outlines in view and dim ones through the wall.
 */
final class ScannerScenario implements ClientScenario {
	private static final BlockPos CELL = new BlockPos(0, 100, 0);

	@Override
	public String name() {
		return "network_scanner";
	}

	@Override
	public void run(TestClient test) {
		test.onServer(ScannerScenario::build);
		test.waitClient("scanner in hand",
				() -> test.minecraft.player.getMainHandItem().getItem() instanceof NetworkScannerItem);
		test.waitTicks(60);
		test.screenshot("outlines");
		checkWallOutlines(test);
	}

	private static void build(MinecraftServer server) {
		var level = server.overworld();
		for (BlockPos pos : BlockPos.betweenClosed(CELL.offset(-4, -1, -3), CELL.offset(6, -1, 8))) {
			level.setBlockAndUpdate(pos, Blocks.SMOOTH_STONE.defaultBlockState());
		}
		level.setBlockAndUpdate(CELL, AEBlocks.CREATIVE_ENERGY_CELL.block().defaultBlockState());
		PartHelper.setPart(level, CELL.east(), null, null, AEParts.GLASS_CABLE.item(AEColor.TRANSPARENT));
		for (int i = 0; i < 9; i++) {
			level.setBlockAndUpdate(CELL.offset(2 + i % 3, i / 3, 0), AEBlocks.INTERFACE.block().defaultBlockState());
		}
		// A wall in front of the right half of the interfaces.
		for (BlockPos pos : BlockPos.betweenClosed(CELL.offset(3, 0, 2), CELL.offset(5, 3, 2))) {
			level.setBlockAndUpdate(pos, Blocks.STONE_BRICKS.defaultBlockState());
		}
		var player = PartRig.player(server);
		ItemStack scanner = new ItemStack(ScannerContent.scanner.get());
		var item = (NetworkScannerItem) scanner.getItem();
		item.injectAEPower(scanner, item.getAEMaxPower(scanner), Actionable.MODULATE);
		ScannerContent.link.set(scanner, new GridLink(level.dimension(), CELL.east()));
		player.setItemInHand(InteractionHand.MAIN_HAND, scanner);
		player.teleportTo(level, CELL.getX() + 2.5, CELL.getY(), CELL.getZ() + 7.5, 160.0F, 10.0F);
	}

	/** The outlines stand around the interfaces: beside the wall, and through it. */
	private static void checkWallOutlines(TestClient test) {
		int open = redPixels(test, "network_scanner-outlines", 0.60, 0.17, 0.70, 0.60);
		int wall = redPixels(test, "network_scanner-outlines", 0.72, 0.17, 0.89, 0.60);
		test.check(open >= 200 && wall >= 200, "red pixels beside the wall " + open + ", over it " + wall);
	}

	/** The colour of a screenshot at this share of its width and height. */
	static int colour(TestClient test, String name, double x, double y) {
		try {
			BufferedImage img = ImageIO.read(new File(test.minecraft.gameDirectory, "screenshots/" + name + ".png"));
			return img.getRGB((int) (img.getWidth() * x), (int) (img.getHeight() * y)) & 0xFFFFFF;
		} catch (IOException e) {
			throw new IllegalStateException(e);
		}
	}

	/** Red pixels in this part of a screenshot, its edges as shares of the width and height. */
	static int redPixels(TestClient test, String name, double left, double top, double right, double bottom) {
		return pixels(test, name, left, top, right, bottom, (r, g, b) -> r - g >= 55 && r - b >= 55);
	}

	/** The same for bright pixels with more green and blue than red: glowing letters. */
	static int brightCyanPixels(TestClient test, String name, double left, double top, double right, double bottom) {
		return pixels(test, name, left, top, right, bottom, (r, g, b) -> g > 150 && b > 150 && g > r);
	}

	private interface Colour {
		boolean is(int red, int green, int blue);
	}

	private static int pixels(TestClient test, String name, double left, double top, double right, double bottom,
			Colour colour) {
		try {
			BufferedImage img = ImageIO.read(new File(test.minecraft.gameDirectory, "screenshots/" + name + ".png"));
			int w = img.getWidth(), h = img.getHeight(), found = 0;
			for (int y = (int) (h * top); y < (int) (h * bottom); y++) {
				for (int x = (int) (w * left); x < (int) (w * right); x++) {
					int rgb = img.getRGB(x, y);
					if (colour.is(rgb >> 16 & 0xFF, rgb >> 8 & 0xFF, rgb & 0xFF)) {
						found++;
					}
				}
			}
			return found;
		} catch (IOException e) {
			throw new IllegalStateException(e);
		}
	}
}
