package com.fiw.synapse.neoforge.clienttest;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

import com.fiw.synapse.client.ring.RingView;
import com.fiw.synapse.holo.HoloTerminalBlockEntity;
import com.fiw.synapse.plush.Fi3w0PlushBlock;
import com.fiw.synapse.plush.PlushContent;
import com.fiw.synapse.plush.PufferfishPlushBlock;
import com.fiw.synapse.ring.RingContent;
import com.fiw.synapse.wrench.WrenchContent;

import net.minecraft.client.Screenshot;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

import com.mojang.blaze3d.platform.InputConstants;

import appeng.api.config.Actionable;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEItemKey;

/**
 * Not a test: films the short clips of the store pages, ten frames a second, as
 * {@code screenshots/clip_<name>_<frame>.png}. {@code scripts/page-media.py} makes the pictures.
 */
final class PageClipsScenario implements ClientScenario {
	private static final int GROUND = -60;
	private static final BlockPos HOLO = new BlockPos(0, 101, 0);

	/** The things a player holds or wears, or the blocks. */
	private final boolean gear;

	PageClipsScenario(boolean gear) {
		this.gear = gear;
	}

	@Override
	public String name() {
		return gear ? "page_clips_gear" : "page_clips_blocks";
	}

	@Override
	public boolean inAll() {
		return false;
	}

	@Override
	public void run(TestClient test) {
		test.onServer(ShowcaseScenario::rules);
		test.client(() -> test.minecraft.getWindow().setWindowed(1920, 1080));
		test.waitTicks(10);
		if (gear) {
			wrench(test);
			visor(test);
		} else {
			hologram(test);
			crops(test);
			plushies(test);
		}
	}

	static void film(TestClient test, String clip, int frames) {
		test.client(() -> test.minecraft.gui.hud.getChat().clearMessages(true));
		for (int frame = 0; frame < frames; frame++) {
			long next = ClientTestMod.ticks + 2;
			var saved = new CompletableFuture<Void>();
			String file = "clip_%s_%03d.png".formatted(clip, frame);
			test.client(() -> {
				test.minecraft.gui.toastManager().clear();
				Screenshot.grab(test.minecraft.gameDirectory, file, test.minecraft.gameRenderer.mainRenderTarget(), 1,
						message -> saved.complete(null));
			});
			saved.orTimeout(30, TimeUnit.SECONDS).join();
			test.waitTicks((int) Math.max(0, next - ClientTestMod.ticks));
		}
	}

	private static void hologram(TestClient test) {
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
			camera.look(new Vec3(1.5, 102.45, 3.1), new Vec3(0.5, 101.66, 0.5));
			test.waitTicks(40);
			HoloLookScenario.power(test, false);
			test.waitTicks(24);
			HoloLookScenario.power(test, true);
			film(test, "holo", 60);
		}
	}

	private static void crops(TestClient test) {
		test.onServer(server -> ShowcaseScenario.crops(server, server.overworld(), 6));
		try (var camera = new LookCamera(test)) {
			camera.look(new Vec3(51.6, GROUND + 3.2, 7), new Vec3(48.4, GROUND + 0.5, 1.8));
			test.waitTicks(100);
			CyberHudScenario.command(test, "fill 47 %d 1 49 %d 3 wheat[age=7]".formatted(GROUND, GROUND));
			film(test, "crops", 60);
		}
	}

	private static void plushies(TestClient test) {
		BlockPos fish = new BlockPos(20, 101, 0);
		test.onServer(server -> {
			var level = server.overworld();
			for (BlockPos pos : BlockPos.betweenClosed(fish.offset(-6, -1, -5), fish.offset(6, -1, 5))) {
				level.setBlockAndUpdate(pos, Blocks.POLISHED_DEEPSLATE.defaultBlockState());
			}
			for (BlockPos pos : BlockPos.betweenClosed(fish.offset(-6, 0, -3), fish.offset(6, 5, -3))) {
				level.setBlockAndUpdate(pos, Blocks.CONCRETE.gray().defaultBlockState());
			}
			level.setBlockAndUpdate(fish, PlushContent.pufferfishPlush.get().defaultBlockState()
					.setValue(PufferfishPlushBlock.FACING, Direction.SOUTH));
			level.setBlockAndUpdate(fish.west(), PlushContent.fi3w0Plush.get().defaultBlockState()
					.setValue(Fi3w0PlushBlock.FACING, Direction.SOUTH));
		});
		try (var camera = new LookCamera(test)) {
			camera.look(new Vec3(20.4, 102.1, 3.2), new Vec3(20, 101.42, 0.5));
			film(test, "plush_a", 8);
			puff(test, fish, true);
			film(test, "plush_b", 16);
			puff(test, fish, false);
			film(test, "plush_c", 8);
		}
	}

	private static void puff(TestClient test, BlockPos fish, boolean puffed) {
		test.onServer(server -> server.overworld().setBlockAndUpdate(fish,
				server.overworld().getBlockState(fish).setValue(PufferfishPlushBlock.PUFFED, puffed)));
	}

	private static void wrench(TestClient test) {
		test.onServer(server -> {
			var player = PartRig.player(server);
			player.setGameMode(GameType.CREATIVE);
			PartRig.lookAt(server, 0.0F);
			player.getInventory().setSelectedSlot(0);
			player.getInventory().setItem(0, new ItemStack(WrenchContent.wrench.get()));
		});
		CyberHudScenario.command(test, "fill -9 100 -9 9 100 9 polished_deepslate", "fill -9 101 -4 9 109 -4 gray_concrete",
				"tp @s 0.5 101 -1.5 180 4");
		test.waitTicks(40);
		// The gear turns once in four seconds: forty frames loop without a seam.
		film(test, "wrench", 40);
	}

	private static void visor(TestClient test) {
		CyberHudScenario.command(test, "clear @s", "gamemode survival @s");
		test.client(() -> {
			test.minecraft.options.guiScale().set(4);
			test.minecraft.resizeGui();
		});
		CyberHudScenario.wear(test);
		CyberHudScenario.command(test, "item replace entity @s weapon.offhand with air", "item replace entity @s hotbar.0 with air",
				"setblock 0 101 0 air");
		// The gear above unlocks advancements; let their toasts go, then put the ring on again.
		test.waitTicks(120);
		ItemStack ring = test.server(server -> RingContent.slot.get(PartRig.player(server)).copy());
		test.onServer(server -> RingContent.slot.set(PartRig.player(server), ItemStack.EMPTY));
		test.waitTicks(20);
		test.onServer(server -> RingContent.slot.set(PartRig.player(server), ring));
		test.waitClient("the start", () -> RingView.bootElapsed() >= 0);
		film(test, "visor_a", 45);
		test.input.hold(InputConstants.KEY_LALT, true);
		film(test, "visor_b", 30);
		test.input.hold(InputConstants.KEY_LALT, false);
	}
}
