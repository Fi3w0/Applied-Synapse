package com.fiw.synapse.neoforge.clienttest;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.Consumer;

import com.fiw.synapse.client.hud.CyberHud;
import com.fiw.synapse.client.hud.HudSettings;
import com.fiw.synapse.client.hud.draw.HudCanvas;
import com.fiw.synapse.client.hud.draw.HudMesh;
import com.fiw.synapse.client.hud.draw.HudPath;
import com.fiw.synapse.client.integration.NetworkMapView;
import com.fiw.synapse.client.ring.RingView;
import com.fiw.synapse.core.integration.IntrusionAlert;
import com.fiw.synapse.integration.NetworkMapPayload;
import com.fiw.synapse.neoforge.gametest.PerfMeter;
import com.fiw.synapse.ring.CraftDonePayload;
import com.fiw.synapse.ring.MeRingItem;
import com.fiw.synapse.ring.RingCard;
import com.fiw.synapse.ring.RingContent;
import com.fiw.synapse.ring.RingStatus;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;

import net.minecraft.client.AttackIndicatorStatus;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.state.gui.GuiElementRenderState;
import net.minecraft.client.renderer.state.gui.GuiRenderState;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;

import com.mojang.blaze3d.platform.InputConstants;

import appeng.api.config.Actionable;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.GenericStack;
import appeng.core.definitions.AEItems;

/**
 * The HUD of a worn ring in every state it has to show: starting up, calm and with everything
 * open in both layouts, with the chat, full and hurt, on snow and at night, under water, on a horse, with popups and boss bars, in creative and
 * spectator, and switched off with its key.
 */
final class CyberHudScenario implements ClientScenario {
	private static final long FRAME_BYTES = 100_000;

	@Override
	public String name() {
		return "cyber_hud";
	}

	@Override
	public void run(TestClient test) {
		test.check(!test.client(CyberHud::replacesVanilla), "the visor shows without a ring");
		wear(test);
		test.waitClient("the start", () -> RingView.bootElapsed() >= 0);
		test.screenshot("boot_start");
		test.waitClient("the link", () -> RingView.bootElapsed() < 0 || RingView.bootElapsed() > RingView.LINKED_AT + 300);
		test.screenshot("boot_linked");
		test.waitClient("the end of the start", () -> RingView.bootElapsed() < 0);
		test.check(test.client(CyberHud::replacesVanilla), "a worn ring does not show the visor");
		test.waitTicks(70);
		test.client(() -> test.minecraft.gui.hud.getChat().clearMessages(true));
		test.screenshot("calm");
		frameIsCheap(test);
		labelsAreKept(test);
		linesMatchPaths(test);
		test.input.hold(InputConstants.KEY_LALT, true);
		test.waitTicks(12);
		test.screenshot("all_corners");
		panels(test, HudSettings.Panels.BOTTOM);
		test.screenshot("all_bottom");
		test.input.hold(InputConstants.KEY_LALT, false);
		// A supply that goes down shows itself.
		test.onServer(server -> RingScenario.accessPoint(server).getGrid().getStorageService().getInventory()
				.extract(AEItemKey.of(Items.ARROW), 7, Actionable.MODULATE, IActionSource.empty()));
		test.waitClient("fewer arrows", () -> RingView.status().network().arrows() == 57);
		test.waitTicks(6);
		test.screenshot("arrows_bottom");
		panels(test, HudSettings.Panels.CORNERS);
		test.screenshot("arrows_corners");
		chat(test);

		// White all around: neon has to read on snow too.
		command(test, "fill -6 99 -3 6 108 -3 minecraft:snow_block", "fill -7 99 -3 -7 108 8 minecraft:snow_block",
				"fill 7 99 -3 7 108 8 minecraft:snow_block", "fill -6 99 -2 6 99 8 minecraft:snow_block",
				"gamerule minecraft:show_advancement_messages false", "damage @s 9",
				"effect give @s minecraft:absorption 60 1 true");
		test.client(() -> test.minecraft.gui.hud.getChat().clearMessages(true));
		test.screenshot("snow_hurt");
		command(test, "effect clear @s", "time set midnight", "fill -7 99 -3 7 108 8 minecraft:air replace minecraft:snow_block",
				"fill -6 99 -2 6 99 8 minecraft:smooth_stone");
		test.onServer(server -> {
			var player = PartRig.player(server);
			player.setHealth(3);
			player.getFoodData().setFoodLevel(5);
			player.getFoodData().setSaturation(0);
		});
		command(test, "effect give @s minecraft:poison 1 0 true");
		test.waitTicks(20);
		test.screenshot("night_low");
		restore(test);

		command(test, "fill -3 100 1 1 103 5 minecraft:water");
		test.onServer(server -> PartRig.player(server).setAirSupply(130));
		test.waitTicks(20);
		test.screenshot("under_water");
		command(test, "fill -3 100 1 1 103 5 minecraft:air", "time set noon");

		command(test, "summon minecraft:horse ~ ~ ~ {Tame:1b,equipment:{saddle:{id:\"minecraft:saddle\",count:1}},"
				+ "Tags:[\"hud\"],NoAI:1b}", "ride @s mount @e[tag=hud,limit=1]",
				"damage @e[tag=hud,limit=1] 6");
		test.waitClient("the horse", () -> test.minecraft.player.getVehicle() != null);
		test.waitTicks(20);
		test.screenshot("horse");
		command(test, "ride @s dismount", "kill @e[tag=hud]", "kill @e[type=item]");
		test.onServer(server -> RingScenario.stand(server));

		popups(test);
		modes(test);
	}

	/** The switch key needs shift, which the injected keyboard cannot hold, so this counts a press of the binding itself. */
	static void panels(TestClient test, HudSettings.Panels panels) {
		test.client(() -> {
			KeyMapping key = Arrays.stream(test.minecraft.options.keyMappings)
					.filter(mapping -> mapping.getName().equals("key.applied_synapse.hud_panels")).findFirst().orElseThrow();
			try {
				var clicks = KeyMapping.class.getDeclaredField("clickCount");
				clicks.setAccessible(true);
				clicks.setInt(key, 1);
			} catch (ReflectiveOperationException e) {
				throw new IllegalStateException(e);
			}
		});
		test.waitClient("the numbers at " + panels, () -> HudSettings.current.get().panels() == panels);
		test.waitTicks(4);
	}

	/** Ten lines of chat, closed and open, over the health pane in both layouts. */
	static void chat(TestClient test) {
		test.client(() -> {
			for (int i = 1; i <= 10; i++) {
				test.minecraft.gui.hud.getChat().addClientSystemMessage(Component.literal("<Steve> Message " + i
						+ " that is long enough to reach over the pane with the health"));
			}
		});
		test.screenshot("chat");
		test.input.key(InputConstants.KEY_T);
		test.waitClient("the chat", () -> test.minecraft.gui.screen() != null);
		test.screenshot("chat_open");
		panels(test, HudSettings.Panels.BOTTOM);
		test.input.hold(InputConstants.KEY_LALT, true);
		test.screenshot("chat_open_bottom");
		test.input.hold(InputConstants.KEY_LALT, false);
		panels(test, HudSettings.Panels.CORNERS);
		test.input.key(InputConstants.KEY_ESCAPE);
		test.waitClient("the chat closed", () -> test.minecraft.gui.screen() == null);
		test.client(() -> test.minecraft.gui.hud.getChat().clearMessages(true));
	}

	/** The visor is built again every frame, so its garbage shows as stutter. */
	private static void frameIsCheap(TestClient test) {
		long bytes = test.client(() -> PerfMeter.bytes(() -> CyberHud.render(new GuiGraphicsExtractor(test.minecraft,
				new GuiRenderState(), 0, 0), test.minecraft.getDeltaTracker())));
		test.check(bytes < FRAME_BYTES, "one frame of the visor allocates " + bytes + " bytes");
		test.check(test.client(() -> firstPart(test, false).equals(firstPart(test, true))),
				"what a layer drew first changes when it draws more in the same frame");
	}

	/** A text made anew each frame has its letters put in order again each time, which was a fifth of the HUD's garbage. */
	private static void labelsAreKept(TestClient test) {
		test.client(() -> {
			var first = drawnText(test, "128/256");
			test.check(drawnText(test, "128/256") == first, "the same label is made again on the next frame");
			test.check(drawnText(test, "129/256") != first, "another number shows the old label");
			for (int i = 0; i < 2000; i++) {
				HudCanvas.label("number " + i);
			}
			test.check(drawnText(test, "128/256") != first, "every label that ever was is kept");
			return null;
		});
	}

	private static FormattedCharSequence drawnText(TestClient test, String text) {
		GuiRenderState state = new GuiRenderState();
		new HudCanvas(new GuiGraphicsExtractor(test.minecraft, state, 0, 0), new HudMesh()).left(text, 0, 0, 1, 0xFFFFFFFF);
		List<FormattedCharSequence> drawn = new ArrayList<>();
		state.forEachText(part -> drawn.add(DrawnText.text(part)));
		return drawn.getLast();
	}

	/** A straight line drawn on its own must land exactly where the same line as a path does. */
	private static void linesMatchPaths(TestClient test) {
		float[][] lines = { { 4, 9, 40, 9, 0.7F }, { 4, 9, 40, 9, 5 }, { 12, 30, 12, 3, 1.1F }, { 50, 7, 3, 28, 2.4F },
				{ 0, 0, 0.2F, 0.1F, 1 } };
		test.client(() -> {
			for (float[] at : lines) {
				for (int color : new int[] { 0xFFFF0066, 0x3000FFCC }) {
					var direct = vertices(test, mesh -> mesh.line(at[0], at[1], at[2], at[3], at[4], color)).asFloatBuffer();
					var path = vertices(test, mesh -> mesh.stroke(HudPath.line(at[0], at[1], at[2], at[3]), at[4], color))
							.asFloatBuffer();
					test.check(direct.remaining() == path.remaining(), "a line has other vertices than its path");
					for (int i = 0; i < direct.limit(); i++) {
						// Every fourth value is a colour, which has to be the same bit for bit.
						boolean same = i % 4 == 3 ? Float.floatToRawIntBits(direct.get(i)) == Float.floatToRawIntBits(path.get(i))
								: Math.abs(direct.get(i) - path.get(i)) < 0.001F;
						test.check(same, "value " + i + " of a line is " + direct.get(i) + ", not " + path.get(i));
					}
				}
			}
			return null;
		});
	}

	private static ByteBuffer vertices(TestClient test, Consumer<HudMesh> drawing) {
		GuiRenderState state = new GuiRenderState();
		HudMesh mesh = new HudMesh().begin(1);
		drawing.accept(mesh);
		mesh.submit(new GuiGraphicsExtractor(test.minecraft, state, 0, 0));
		return first(state);
	}

	/** The vertices of a mesh's first part, read after the mesh was maybe used and grown again. */
	private static ByteBuffer firstPart(TestClient test, boolean more) {
		GuiRenderState state = new GuiRenderState();
		GuiGraphicsExtractor graphics = new GuiGraphicsExtractor(test.minecraft, state, 0, 0);
		HudMesh mesh = new HudMesh().begin(1);
		mesh.disc(20, 20, 9, 0xFF00FFCC);
		mesh.submit(graphics);
		for (int i = 0; more && i < 100; i++) {
			mesh.glow(60, 60, 30, 0xFFFF0066);
		}
		mesh.submit(graphics);
		return first(state);
	}

	private static ByteBuffer first(GuiRenderState state) {
		List<GuiElementRenderState> parts = new ArrayList<>();
		state.forEachElement(parts::add, GuiRenderState.TraverseRange.ALL);
		try (var buffer = new ByteBufferBuilder(256)) {
			var builder = new BufferBuilder(buffer, PrimitiveTopology.QUADS, DefaultVertexFormat.POSITION_COLOR);
			parts.getFirst().buildVertices(builder);
			try (var built = builder.buildOrThrow()) {
				var vertices = built.vertexBuffer();
				return ByteBuffer.allocate(vertices.remaining()).order(ByteOrder.nativeOrder()).put(vertices).flip();
			}
		}
	}

	private static void popups(TestClient test) {
		command(test, "bossbar add test:boss \"Ender Dragon\"", "bossbar set test:boss players @s",
				"bossbar set test:boss value 60");
		test.waitTicks(100);
		test.onServer(server -> CraftDonePayload.send(PartRig.player(server),
				RingScenario.accessPoint(server).getGrid(),
				new GenericStack(AEItemKey.of(AEItems.LOGIC_PROCESSOR.asItem()), 64)));
		test.waitTicks(12);
		test.screenshot("craft_done");
		panels(test, HudSettings.Panels.BOTTOM);
		test.screenshot("craft_done_bottom");
		panels(test, HudSettings.Panels.CORNERS);
		command(test, "bossbar remove test:boss");
		test.waitTicks(70);
		test.onServer(server -> {
			ItemStack ring = RingScenario.worn(server);
			MeRingItem item = (MeRingItem) ring.getItem();
			item.extractAEPower(ring, item.getAECurrentPower(ring) * 0.9, Actionable.MODULATE);
			RingContent.slot.set(PartRig.player(server), ring);
		});
		test.waitClient("the low ring", () -> RingView.status().energy() < RingView.status().maxEnergy() * 0.15);
		test.waitTicks(12);
		test.screenshot("low_energy");
		test.waitTicks(100);
		// One player is alone in this world, so the alert comes from here.
		test.client(() -> NetworkMapView.receive(new NetworkMapPayload(true, Level.OVERWORLD, List.of(),
				new IntrusionAlert("Herobrine", 20, 100, -14), 0)));
		test.waitTicks(4);
		test.screenshot("intrusion");
		test.waitTicks(100);
	}

	private static void modes(TestClient test) {
		test.client(() -> test.minecraft.options.attackIndicator().set(AttackIndicatorStatus.HOTBAR));
		// So slow that the picture catches the charge.
		command(test, "attribute @s minecraft:attack_speed base set 3");
		test.input.click(TestInput.LEFT);
		test.screenshot("hotbar_indicator");
		test.client(() -> test.minecraft.options.attackIndicator().set(AttackIndicatorStatus.CROSSHAIR));
		test.waitTicks(30);
		test.input.click(TestInput.LEFT);
		test.screenshot("crosshair_charge");
		command(test, "attribute @s minecraft:attack_speed base set 4",
				"summon minecraft:pig ~ ~ ~-2 {NoAI:1b,Tags:[\"hud\"]}", "attribute @e[tag=hud,limit=1] minecraft:waypoint_transmit_range base set 100",
				"rotate @s 180 25");
		test.waitTicks(40);
		test.check(test.client(() -> test.minecraft.crosshairPickEntity != null), "no target under the crosshair");
		test.screenshot("crosshair_target");
		JadeBox.checkIfLoaded(test);
		command(test, "tp @e[tag=hud] ~ -100 ~", "rotate @s 180 10");
		command(test, "gamemode creative");
		test.waitTicks(10);
		test.screenshot("creative");
		test.client(() -> test.hideHud(true));
		test.screenshot("hidden");
		test.client(() -> test.hideHud(false));
		command(test, "gamemode spectator");
		test.waitClient("vanilla back in spectator", () -> !CyberHud.replacesVanilla());
		test.input.key(InputConstants.KEY_1);
		test.screenshot("spectator");
		command(test, "gamemode survival");
		test.waitClient("the visor back", CyberHud::replacesVanilla);
		test.input.key(InputConstants.KEY_H);
		test.waitClient("the visor off", () -> !HudSettings.current.get().replaceVanilla());
		test.waitTicks(5);
		test.screenshot("switched_off");
		test.input.key(InputConstants.KEY_H);
		test.waitClient("the visor on", CyberHud::replacesVanilla);
	}

	/** A linked ring near a real network, with a hotbar that shows counts, wear and a cooldown. */
	static void wear(TestClient test) {
		test.onServer(RingScenario::build);
		test.waitServer("the access point online", server -> RingScenario.accessPoint(server).isActive());
		command(test, "difficulty easy", "gamerule minecraft:spawn_mobs false", "time set noon", "gamerule minecraft:advance_time false",
				"item replace entity @s hotbar.0 with minecraft:diamond_sword[minecraft:damage=900]",
				"item replace entity @s hotbar.1 with minecraft:iron_pickaxe[minecraft:damage=40]",
				"item replace entity @s hotbar.2 with minecraft:bow", "item replace entity @s hotbar.3 with minecraft:torch 64",
				"item replace entity @s hotbar.4 with minecraft:cobblestone 48",
				"item replace entity @s hotbar.6 with minecraft:ender_pearl 16",
				"item replace entity @s hotbar.7 with minecraft:golden_carrot 23",
				"item replace entity @s hotbar.8 with ae2:wireless_crafting_terminal",
				"item replace entity @s weapon.offhand with minecraft:shield[minecraft:damage=120]",
				"item replace entity @s armor.head with minecraft:iron_helmet",
				"item replace entity @s armor.chest with minecraft:diamond_chestplate",
				"item replace entity @s armor.legs with minecraft:iron_leggings", "xp set @s 27 levels",
				"xp set @s 60 points");
		test.onServer(server -> {
			RingScenario.equip(server);
			var inventory = RingScenario.accessPoint(server).getGrid().getStorageService().getInventory();
			inventory.insert(AEItemKey.of(Items.TOTEM_OF_UNDYING), 1, Actionable.MODULATE, IActionSource.empty());
			ItemStack ring = RingScenario.worn(server);
			MeRingItem.cards(ring).addItems(new ItemStack(RingContent.card(RingCard.TOTEM_BACKUP)));
			RingContent.slot.set(PartRig.player(server), ring);
		});
		test.waitClient("the ring online on the client", () -> RingView.status().worn()
				&& RingView.status().status() == RingStatus.ONLINE && RingView.status().network() != null);
	}

	private static void restore(TestClient test) {
		test.onServer(server -> {
			var player = PartRig.player(server);
			player.setHealth(player.getMaxHealth());
			player.getFoodData().setFoodLevel(17);
			player.getFoodData().setSaturation(5);
		});
	}

	static void command(TestClient test, String... commands) {
		test.onServer(server -> {
			for (String command : commands) {
				run(server, command);
			}
		});
	}

	private static void run(MinecraftServer server, String command) {
		var source = PartRig.player(server).createCommandSourceStack()
				.withPermission(net.minecraft.server.permissions.LevelBasedPermissionSet.OWNER).withSuppressedOutput();
		server.getCommands().performPrefixedCommand(source, command);
	}
}
