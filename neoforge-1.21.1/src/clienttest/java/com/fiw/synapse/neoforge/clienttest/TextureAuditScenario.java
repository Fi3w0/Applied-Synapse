package com.fiw.synapse.neoforge.clienttest;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

import com.fiw.synapse.AppliedSynapse;
import com.fiw.synapse.bus.BusContent;
import com.fiw.synapse.community.CommunityContent;
import com.fiw.synapse.crafting.WatchdogContent;
import com.fiw.synapse.crafting.queue.CraftingQueueContent;
import com.fiw.synapse.emitter.EmitterContent;
import com.fiw.synapse.farming.FarmingContent;
import com.fiw.synapse.holo.HoloContent;
import com.fiw.synapse.plush.PlushContent;
import com.fiw.synapse.pylon.PylonContent;
import com.fiw.synapse.security.SecurityContent;
import com.fiw.synapse.stock.StockContent;
import com.fiw.synapse.terminal.TerminalContent;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.Vec3;

import appeng.api.parts.IPartItem;
import appeng.api.parts.PartHelper;
import appeng.api.util.AEColor;
import appeng.core.definitions.AEBlocks;
import appeng.core.definitions.AEParts;

/**
 * Pictures for a texture review: every item of the mod drawn by the game's item renderer on
 * a plain screen (positions written to {@code audit-items.txt}), and a close-up of every
 * placed block and every part on a powered cable, with the HUD hidden.
 */
final class TextureAuditScenario implements ClientScenario {
	private static final BlockPos PARTS = new BlockPos(0, 101, 0);
	private static final BlockPos BLOCKS = new BlockPos(0, 101, 8);
	private static final int COLUMNS = 10;
	private static final int CELL = 22;

	@Override
	public String name() {
		return "texture_audit";
	}

	@Override
	public void run(TestClient test) {
		List<Item> items = new ArrayList<>();
		test.client(() -> BuiltInRegistries.ITEM.forEach(item -> {
			if (BuiltInRegistries.ITEM.getKey(item).getNamespace().equals(AppliedSynapse.MOD_ID)) {
				items.add(item);
			}
		}));
		test.client(() -> BakedModelChecks.check(test, items));
		test.client(() -> test.minecraft.setScreen(new IconScreen(items)));
		test.waitTicks(10);
		test.screenshot("icons");
		test.client(() -> writeManifest(test, items));
		test.client(() -> test.minecraft.setScreen(null));

		test.onServer(TextureAuditScenario::build);
		try (var camera = new LookCamera(test)) {
			test.waitTicks(60);
			List<String> parts = partIds();
			for (int i = 0; i < parts.size(); i++) {
				// the part sits on the south face of its cable block
				shoot(camera, PARTS.getX() + 2 * i + 0.5, PARTS.getY() + 0.5, PARTS.getZ() + 0.9, 1.5, parts.get(i));
			}
			List<String> blocks = blockIds();
			for (int i = 0; i < blocks.size(); i++) {
				shoot(camera, BLOCKS.getX() + 2 * i + 0.5, BLOCKS.getY() + 0.45, BLOCKS.getZ() + 0.5, 2.1, blocks.get(i));
			}
		}
	}

	private static void shoot(LookCamera camera, double cx, double cy, double cz, double distance, String id) {
		camera.shoot(new Vec3(cx + distance * 0.5, cy + 0.45 * distance, cz + distance * 0.87), new Vec3(cx, cy, cz),
				"world_" + id);
	}

	private static List<Supplier<? extends IPartItem<?>>> partItems() {
		return List.of(BusContent.importBus, BusContent.exportBus, BusContent.storageBus, FarmingContent.plane,
				() -> (IPartItem<?>) EmitterContent.item.get(), () -> (IPartItem<?>) WatchdogContent.item.get(),
				TerminalContent.emitterTerminal, () -> (IPartItem<?>) CommunityContent.item.get());
	}

	private static List<String> partIds() {
		List<String> ids = new ArrayList<>();
		for (var part : partItems()) {
			ids.add(BuiltInRegistries.ITEM.getKey(part.get().asItem()).getPath());
		}
		return ids;
	}

	private static List<Supplier<Block>> blockList() {
		return List.of(StockContent.block, SecurityContent.block, CraftingQueueContent.block, PylonContent.block,
				HoloContent.block, PlushContent.fi3w0Plush, PlushContent.pufferfishPlush);
	}

	private static List<String> blockIds() {
		List<String> ids = new ArrayList<>();
		for (var block : blockList()) {
			ids.add(BuiltInRegistries.BLOCK.getKey(block.get()).getPath());
		}
		return ids;
	}

	private static void build(MinecraftServer server) {
		ServerLevel level = server.overworld();
		for (BlockPos pos : BlockPos.betweenClosed(PARTS.offset(-4, -1, -4), BLOCKS.offset(18, -1, 6))) {
			level.setBlockAndUpdate(pos, Blocks.SMOOTH_STONE.defaultBlockState());
		}
		// Parts: a cable line with one part per second block, powered from one end. Eight
		// channel users is the most an ad-hoc network carries.
		level.setBlockAndUpdate(PARTS.west(), AEBlocks.CREATIVE_ENERGY_CELL.block().defaultBlockState());
		var parts = partItems();
		for (int x = 0; x < 2 * parts.size() - 1; x++) {
			PartHelper.setPart(level, PARTS.east(x), null, null, AEParts.GLASS_CABLE.item(AEColor.TRANSPARENT));
		}
		for (int i = 0; i < parts.size(); i++) {
			PartHelper.setPart(level, PARTS.east(2 * i), Direction.SOUTH, null, parts.get(i).get());
		}
		// Blocks: each on a creative energy cell so the AE2 ones are powered.
		var blocks = blockList();
		for (int i = 0; i < blocks.size(); i++) {
			BlockPos pos = BLOCKS.east(2 * i);
			level.setBlockAndUpdate(pos.below(), AEBlocks.CREATIVE_ENERGY_CELL.block().defaultBlockState());
			BlockState state = blocks.get(i).get().defaultBlockState();
			if (state.hasProperty(HorizontalDirectionalBlock.FACING)) {
				state = state.setValue(HorizontalDirectionalBlock.FACING, Direction.SOUTH);
			} else if (state.hasProperty(BlockStateProperties.FACING)) {
				state = state.setValue(BlockStateProperties.FACING, Direction.SOUTH);
			}
			level.setBlockAndUpdate(pos, state);
		}
		PartRig.player(server).setGameMode(GameType.SPECTATOR);
	}

	private static void writeManifest(TestClient test, List<Item> items) {
		int scale = (int) test.minecraft.getWindow().getGuiScale();
		StringBuilder out = new StringBuilder("scale " + scale + "\n");
		for (int i = 0; i < items.size(); i++) {
			int[] at = IconScreen.slot(i);
			out.append(BuiltInRegistries.ITEM.getKey(items.get(i)).getPath()).append(' ')
					.append(at[0] * scale).append(' ').append(at[1] * scale).append(' ').append(16 * scale).append('\n');
		}
		try {
			Files.writeString(new File(test.minecraft.gameDirectory, "audit-items.txt").toPath(), out,
					StandardCharsets.UTF_8);
		} catch (IOException e) {
			throw new IllegalStateException(e);
		}
	}

	/** Every item on an inventory grey, in a fixed grid. */
	private static final class IconScreen extends Screen {
		private final List<Item> items;

		IconScreen(List<Item> items) {
			super(Component.literal("texture audit"));
			this.items = items;
		}

		static int[] slot(int index) {
			return new int[] { 8 + (index % COLUMNS) * CELL + 3, 8 + (index / COLUMNS) * CELL + 3 };
		}

		@Override
		public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float a) {
			graphics.fill(0, 0, width, height, 0xFFC6C6C6);
		}

		@Override
		public void render(GuiGraphics graphics, int mouseX, int mouseY, float a) {
			renderBackground(graphics, mouseX, mouseY, a);
			for (int i = 0; i < items.size(); i++) {
				int[] at = slot(i);
				graphics.fill(at[0] - 1, at[1] - 1, at[0] + 17, at[1] + 17, 0xFF8B8B8B);
				graphics.renderItem(new ItemStack(items.get(i)), at[0], at[1]);
			}
		}

		@Override
		public boolean isPauseScreen() {
			return false;
		}
	}
}
