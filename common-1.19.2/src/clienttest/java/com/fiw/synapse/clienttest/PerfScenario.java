package com.fiw.synapse.clienttest;

import java.util.List;

import com.fiw.synapse.AppliedSynapse;
import com.fiw.synapse.client.hud.CyberHud;
import com.fiw.synapse.client.hud.HudSettings;
import com.fiw.synapse.client.hud.RingHud;
import com.fiw.synapse.client.ring.RingView;
import com.fiw.synapse.gametest.PerfMeter;
import com.fiw.synapse.holo.HoloContent;
import com.fiw.synapse.holo.HoloTerminalBlockEntity;
import com.fiw.synapse.pylon.PylonContent;
import com.fiw.synapse.ring.RingContent;
import com.fiw.synapse.ring.RingLookData;

import com.fiw.synapse.client.compat.GuiGraphics;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.Items;

import appeng.api.config.Actionable;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEItemKey;

/**
 * Logs what one frame of the HUD and of a hologram costs, as {@code PERF} lines. Like the
 * server's PerfReport it never fails on a number and only runs by name.
 */
final class PerfScenario implements ClientScenario {
	private static final BlockPos HOLO = new BlockPos(2, 100, -1);
	private static final BlockPos MACHINE = new BlockPos(3, 100, -1);

	@Override
	public String name() {
		return "perf";
	}

	@Override
	public boolean inAll() {
		return false;
	}

	@Override
	public void run(TestClient test) {
		CyberHudScenario.wear(test);
		test.onServer(server -> {
			var stored = RingScenario.accessPoint(server).getGrid().getStorageService().getInventory();
			for (var item : List.of(Items.IRON_INGOT, Items.GOLD_INGOT, Items.DIAMOND, Items.COAL, Items.REDSTONE,
					Items.STONE)) {
				stored.insert(AEItemKey.of(item), 500, Actionable.MODULATE, IActionSource.empty());
			}
			server.overworld().setBlockAndUpdate(HOLO, HoloContent.block.get().defaultBlockState());
			server.overworld().setBlockAndUpdate(MACHINE, PylonContent.block.get().defaultBlockState());
		});
		test.waitClient("the hologram", () -> test.minecraft.level.getBlockEntity(HOLO)
				instanceof HoloTerminalBlockEntity holo && holo.preview().size() == 6);
		test.waitClient("the end of the start", () -> RingView.bootElapsed() < 0);
		test.waitTicks(20);
		test.client(() -> measure(test));
	}

	private static void measure(TestClient test) {
		var minecraft = test.minecraft;
		var delta = minecraft.getFrameTime();
		PerfMeter meter = new PerfMeter();
		meter.measure("visor, one frame", () -> CyberHud.render(graphics(test), delta));
		meter.measure("compass and readouts, one frame", () -> RingHud.render(graphics(test), delta));
		var player = minecraft.player;
		var playerRenderer = minecraft.getEntityRenderDispatcher().getRenderer(player);
		meter.measure("player with a ring, one frame", () -> playerRenderer.render(player, 0, 0,
				new com.mojang.blaze3d.vertex.PoseStack(), minecraft.renderBuffers().bufferSource(), 15728880));
		RingLookData look = RingContent.look.of(player);
		look(player, RingLookData.NONE);
		meter.measure("player without a ring, one frame", () -> playerRenderer.render(player, 0, 0,
				new com.mojang.blaze3d.vertex.PoseStack(), minecraft.renderBuffers().bufferSource(), 15728880));
		look(player, look);
		// Everything open, as with the key held down.
		var showAll = HudSettings.showAll;
		HudSettings.showAll = () -> true;
		try {
			for (long end = System.nanoTime() + 1_500_000_000L; System.nanoTime() < end;) {
				CyberHud.render(graphics(test), delta);
				RingHud.render(graphics(test), delta);
			}
			meter.measure("visor, all open", () -> CyberHud.render(graphics(test), delta));
			meter.measure("compass and readouts, all open", () -> RingHud.render(graphics(test), delta));
		} finally {
			HudSettings.showAll = showAll;
		}
		var machine = minecraft.level.getBlockEntity(MACHINE);
		var holo = minecraft.level.getBlockEntity(HOLO);
		var dispatcher = minecraft.getBlockEntityRenderDispatcher();
		meter.measure("hologram, one frame", () -> dispatcher.render(holo, 0,
				new com.mojang.blaze3d.vertex.PoseStack(), minecraft.renderBuffers().bufferSource()));
		meter.measure("charging pylon, one frame", () -> dispatcher.render(machine, 0,
				new com.mojang.blaze3d.vertex.PoseStack(), minecraft.renderBuffers().bufferSource()));
		meter.lines().forEach(AppliedSynapse.LOGGER::info);
	}

	private static void look(net.minecraft.world.entity.player.Player player, RingLookData look) {
		ClientLoader.setLook(player, look);
	}

	/** Collects like the game's own, and is thrown away instead of drawn. */
	private static GuiGraphics graphics(TestClient test) {
		return new GuiGraphics(test.minecraft, test.minecraft.renderBuffers().bufferSource());
	}
}
