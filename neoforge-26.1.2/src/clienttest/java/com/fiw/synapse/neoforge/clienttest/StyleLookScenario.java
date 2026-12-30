package com.fiw.synapse.neoforge.clienttest;

import java.util.List;
import java.util.Set;

import com.fiw.synapse.bus.BusContent;
import com.fiw.synapse.crafting.queue.CraftingQueueContent;
import com.fiw.synapse.holo.HoloContent;
import com.fiw.synapse.neoforge.clienttest.looks.MockKit;
import com.fiw.synapse.neoforge.clienttest.looks.MockPainter;
import com.fiw.synapse.neoforge.clienttest.looks.MockScreen;
import com.fiw.synapse.pylon.PylonContent;
import com.fiw.synapse.ring.RingCard;
import com.fiw.synapse.ring.RingContent;
import com.fiw.synapse.security.SecurityContent;
import com.fiw.synapse.stock.StockContent;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

import appeng.api.parts.IPartItem;
import appeng.api.parts.PartHelper;
import appeng.api.util.AEColor;
import appeng.core.definitions.AEBlocks;
import appeng.core.definitions.AEItems;
import appeng.core.definitions.AEParts;

/**
 * This mod's blocks, buses and icons photographed between AE2's and vanilla's own, to judge
 * whether they belong there: machines with and without power, several moments of their
 * movement, buses next to the AE2 bus each comes from, and the ring in the hand.
 */
final class StyleLookScenario implements ClientScenario {
	private static final BlockPos ROW = new BlockPos(0, 101, 0);
	private static final BlockPos PARTS = new BlockPos(0, 101, 12);

	@Override
	public String name() {
		return "style_look";
	}

	@Override
	public void run(TestClient test) {
		test.onServer(StyleLookScenario::build);
		test.client(() -> test.minecraft.setScreen(new MockScreen(new IconRows())));
		test.waitTicks(10);
		test.screenshot("icons");
		test.client(() -> test.minecraft.setScreen(null));
		stand(test, 4.5, 101, -3.5, 0.0F, 8.0F);
		test.waitTicks(20);
		test.screenshot("ring_first_person");
		hold(test, AEItems.FLUIX_PEARL.asItem(), "pearl_first_person");
		hold(test, StockContent.block.get().asItem(), "block_first_person");

		int[] fov = new int[1];
		test.client(() -> {
			test.minecraft.options.hideGui = true;
			fov[0] = test.minecraft.options.fov().get();
			test.minecraft.options.fov().set(40);
			test.minecraft.options.fovEffectScale().set(0.0);
		});
		test.onServer(server -> PartRig.player(server).setGameMode(GameType.SPECTATOR));
		for (int i = 0; i < machines().size(); i++) {
			double x = 6 * i + 2;
			look(test, x, 101.5, 0.5, 5.2);
			test.screenshot("machine_" + i);
			look(test, x - 0.5, 101.5, 0.5, 2.1);
			for (int moment = 0; moment < 4; moment++) {
				test.screenshot("machine_" + i + "_close_" + moment);
				test.waitTicks(9);
			}
			look(test, x + 1.5, 101.5, 0.5, 2.1);
			test.screenshot("machine_" + i + "_off");
		}
		for (int pair = 0; pair < 3; pair++) {
			look(test, 4 * pair + 1.5, 101.5, 12.9, 2.6);
			test.screenshot("buses_" + pair);
		}
		test.client(() -> {
			test.minecraft.options.hideGui = false;
			test.minecraft.options.fov().set(fov[0]);
		});
	}

	private static void hold(TestClient test, Item item, String picture) {
		test.onServer(server -> PartRig.player(server).setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(item)));
		test.waitTicks(20);
		test.screenshot(picture);
	}

	private static List<Block> machines() {
		return List.of(StockContent.block.get(), CraftingQueueContent.block.get(), SecurityContent.block.get(),
				PylonContent.block.get(), HoloContent.block.get());
	}

	private static List<Block> neighbours() {
		return List.of(AEBlocks.MOLECULAR_ASSEMBLER.block(), AEBlocks.PATTERN_PROVIDER.block(),
				AEBlocks.IO_PORT.block(), AEBlocks.CHARGER.block(), AEBlocks.CONDENSER.block());
	}

	private static List<Item> busPairs() {
		return List.of(AEParts.IMPORT_BUS.asItem(), BusContent.importBus.get().asItem(), AEParts.EXPORT_BUS.asItem(),
				BusContent.exportBus.get().asItem(), AEParts.STORAGE_BUS.asItem(), BusContent.storageBus.get().asItem());
	}

	private static void stand(TestClient test, double x, double y, double z, float yaw, float pitch) {
		test.onServer(server -> PartRig.player(server).teleportTo(server.overworld(), x, y, z, Set.of(), yaw, pitch,
				true));
	}

	private static void look(TestClient test, double x, double y, double z, double distance) {
		double ex = x + distance * 0.45;
		double ey = y + distance * 0.42;
		double ez = z + distance * 0.87;
		float yaw = (float) Math.toDegrees(Math.atan2(ex - x, z - ez));
		float pitch = (float) Math.toDegrees(Math.atan2(ey - y, Math.hypot(x - ex, z - ez)));
		stand(test, ex, ey - 1.62, ez, yaw, pitch);
		test.waitTicks(15);
	}

	private static void build(MinecraftServer server) {
		ServerLevel level = server.overworld();
		for (BlockPos pos : BlockPos.betweenClosed(ROW.offset(-4, -1, -4), ROW.offset(34, -1, 28))) {
			level.setBlockAndUpdate(pos, Blocks.SMOOTH_STONE.defaultBlockState());
		}
		for (int i = 0; i < machines().size(); i++) {
			// An AE2 block, the machine with power, and the machine without.
			BlockPos at = ROW.east(6 * i);
			level.setBlockAndUpdate(at, neighbours().get(i).defaultBlockState());
			level.setBlockAndUpdate(at.east().below(), AEBlocks.CREATIVE_ENERGY_CELL.block().defaultBlockState());
			for (int x = 1; x <= 3; x += 2) {
				var state = machines().get(i).defaultBlockState();
				if (state.hasProperty(net.minecraft.world.level.block.HorizontalDirectionalBlock.FACING)) {
					state = state.setValue(net.minecraft.world.level.block.HorizontalDirectionalBlock.FACING,
							Direction.SOUTH);
				}
				level.setBlockAndUpdate(at.east(x), state);
			}
		}
		level.setBlockAndUpdate(PARTS.west(), AEBlocks.CREATIVE_ENERGY_CELL.block().defaultBlockState());
		for (int x = 0; x < 12; x++) {
			PartHelper.setPart(level, PARTS.east(x), null, null, AEParts.GLASS_CABLE.item(AEColor.TRANSPARENT));
		}
		var buses = busPairs();
		for (int i = 0; i < buses.size(); i++) {
			int x = i / 2 * 4 + i % 2 * 2;
			PartHelper.setPart(level, PARTS.east(x), Direction.SOUTH, null, (IPartItem<?>) buses.get(i));
		}
		var player = PartRig.player(server);
		player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(RingContent.ring.get()));
	}

	/** Rows of slots: this mod's item and next to it the AE2 and vanilla items it lives with. */
	private static final class IconRows implements MockPainter {
		private static List<Item> items() {
			return List.of(RingContent.ring.get(), AEItems.FLUIX_PEARL.asItem(), Items.CLOCK, Items.NAUTILUS_SHELL,
					RingContent.cards.get(RingCard.AUTO_FEED).get(), AEItems.SPEED_CARD.asItem(), AEItems.ENERGY_CARD.asItem(),
					AEItems.CRAFTING_CARD.asItem(),
					StockContent.block.get().asItem(), AEBlocks.MOLECULAR_ASSEMBLER.asItem(),
					AEBlocks.CHARGER.asItem(), AEBlocks.INTERFACE.asItem(),
					BusContent.importBus.get().asItem(), AEParts.IMPORT_BUS.asItem(),
					BusContent.exportBus.get().asItem(), AEParts.EXPORT_BUS.asItem(),
					BusContent.storageBus.get().asItem(), AEParts.STORAGE_BUS.asItem());
		}

		@Override
		public String name() {
			return "style_icons";
		}

		@Override
		public int width() {
			return 300;
		}

		@Override
		public int height() {
			return 190;
		}

		@Override
		public void paint(MockKit k, int x, int y) {
			k.rect(x, y, width(), height(), 0xFFC6C6C6);
			var items = items();
			for (int i = 0; i < items.size(); i++) {
				int sx = x + 6 + i % 6 * 49;
				int sy = y + 6 + i / 6 * 60;
				k.rect(sx, sy, 48, 48, 0xFF8B8B8B);
				k.g.pose().pushMatrix();
				k.g.pose().translate(sx, sy);
				k.g.pose().scale(3, 3);
				k.item(new ItemStack(items.get(i)), 0, 0);
				k.g.pose().popMatrix();
			}
		}
	}
}
