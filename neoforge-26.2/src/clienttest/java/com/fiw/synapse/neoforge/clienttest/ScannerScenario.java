package com.fiw.synapse.neoforge.clienttest;

import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.util.Set;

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
		scanner.set(ScannerContent.link.get(), new GridLink(level.dimension(), CELL.east()));
		player.setItemInHand(InteractionHand.MAIN_HAND, scanner);
		player.teleportTo(level, CELL.getX() + 2.5, CELL.getY(), CELL.getZ() + 7.5, Set.of(), 160.0F, 10.0F, true);
	}

	/** Confirm the through-wall outlines rendered over the stone brick wall on the right half. */
	private static void checkWallOutlines(TestClient test) {
		File file = new File(test.minecraft.gameDirectory, "screenshots/network_scanner-outlines.png");
		try {
			BufferedImage img = ImageIO.read(file);
			int w = img.getWidth(), h = img.getHeight(), red = 0;
			for (int y = (int) (h * 0.17); y < (int) (h * 0.60); y++) {
				for (int x = (int) (w * 0.72); x < (int) (w * 0.89); x++) {
					int rgb = img.getRGB(x, y);
					int r = (rgb >> 16) & 0xFF, g = (rgb >> 8) & 0xFF, b = rgb & 0xFF;
					if (r - g >= 55 && r - b >= 55) {
						red++;
					}
				}
			}
			test.check(red >= 200, "through-wall scanner outlines missing over stone wall (" + red + " red pixels)");
		} catch (IOException e) {
			throw new IllegalStateException(e);
		}
	}
}
