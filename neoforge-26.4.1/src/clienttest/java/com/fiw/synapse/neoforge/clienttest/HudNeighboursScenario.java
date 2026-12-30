package com.fiw.synapse.neoforge.clienttest;

import java.util.List;
import java.util.Locale;

import com.fiw.synapse.admin.FeatureToggleManager;
import com.fiw.synapse.client.hud.HudSettings;
import com.fiw.synapse.client.ring.RingView;

import net.minecraft.client.gui.Hud;
import net.minecraft.client.gui.components.SubtitleOverlay;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.scores.DisplaySlot;

import com.mojang.blaze3d.platform.InputConstants;

/**
 * What Minecraft writes over the world beside a worn ring's HUD: subtitles, the message and the item name
 * over the hotbar, a server's full scoreboard and a title. {@link HudChecks} fails the pictures where texts meet.
 */
final class HudNeighboursScenario implements ClientScenario {
	/** The window Minecraft starts with, and the smallest one. */
	private static final List<int[]> WINDOWS = List.of(new int[] { 854, 480 }, new int[] { 640, 480 });

	@Override
	public String name() {
		return "hud_neighbours";
	}

	@Override
	public void run(TestClient test) {
		int width = test.client(() -> test.minecraft.getWindow().getWidth());
		int height = test.client(() -> test.minecraft.getWindow().getHeight());
		CyberHudScenario.wear(test);
		CyberHudScenario.command(test, "gamerule minecraft:show_advancement_messages false");
		test.waitClient("the end of the start", () -> RingView.bootElapsed() < 0);
		test.waitTicks(100);
		test.client(() -> {
			test.minecraft.gui.hud.getChat().clearMessages(true);
			test.minecraft.options.showSubtitles().set(true);
		});
		// So the next picture does not have to wait.
		displayTime(test, 0.5);
		CyberHudScenario.command(test, "item replace entity @s hotbar.5 with minecraft:waxed_weathered_cut_copper_stairs");
		test.input.hold(InputConstants.KEY_LALT, true);
		try {
			for (int[] window : WINDOWS) {
				SmallWindowScenario.resize(test, window[0], window[1]);
				for (HudSettings.Panels panels : HudSettings.Panels.values()) {
					show(test, panels);
					pictures(test, window[0] + "_" + panels.name().toLowerCase(Locale.ROOT));
				}
			}
		} finally {
			test.input.hold(InputConstants.KEY_LALT, false);
			test.client(() -> test.minecraft.options.showSubtitles().set(false));
			displayTime(test, 1);
			show(test, HudSettings.Panels.CORNERS);
			SmallWindowScenario.resize(test, width, height);
		}
	}

	private static void show(TestClient test, HudSettings.Panels panels) {
		if (HudSettings.current.get().panels() != panels) {
			CyberHudScenario.panels(test, panels);
		}
	}

	private static void pictures(TestClient test, String name) {
		CyberHudScenario.command(test, "scoreboard objectives add side dummy \"play.example.net\"",
				"scoreboard objectives setdisplay sidebar side");
		for (int i = 1; i <= 15; i++) {
			CyberHudScenario.command(test, "scoreboard players set Line_number_" + i + " side " + i);
		}
		test.waitClient("the scoreboard", () -> test.minecraft.level.getScoreboard().getDisplayObjective(DisplaySlot.SIDEBAR) != null);
		test.waitTicks(3);
		test.screenshot("sidebar_" + name);
		CyberHudScenario.command(test, "scoreboard objectives remove side", "title @s times 0 40 0",
				"title @s subtitle \"The network is under attack\"", "title @s title \"Lockdown\"");
		test.waitTicks(3);
		test.screenshot("title_" + name);
		CyberHudScenario.command(test, "title @s clear");

		// Slot 6 gives its name, and the longest message of ours comes with it.
		test.input.key(InputConstants.KEY_6);
		test.client(() -> test.minecraft.player.sendOverlayMessage(FeatureToggleManager.disabledMessage("me_stock_keeper")));
		test.screenshot("messages_" + name);
		test.input.key(InputConstants.KEY_1);
		test.client(() -> test.minecraft.player.sendOverlayMessage(Component.empty()));
		test.waitTicks(30);

		displayTime(test, 1);
		test.client(() -> subtitles(test));
		test.waitClient("the subtitles", () -> HudChecks.shows(test, "subtitles.entity.creeper.primed"));
		test.screenshot("subtitles_" + name);
		displayTime(test, 0.5);
		test.waitClient("the subtitles gone", () -> !HudChecks.shows(test, "subtitles.entity.creeper.primed"));
	}

	/** How long names, messages and subtitles stay, as a share of the usual time. */
	private static void displayTime(TestClient test, double share) {
		test.client(() -> test.minecraft.options.notificationDisplayTime().set(share));
	}

	/** The game under test may have no sound device: then no sound is played, and none is near enough to hear. */
	private static void subtitles(TestClient test) {
		try {
			var field = Hud.class.getDeclaredField("subtitleOverlay");
			field.setAccessible(true);
			var overlay = (SubtitleOverlay) field.get(test.minecraft.gui.hud);
			var player = test.minecraft.player;
			for (SoundEvent sound : List.of(SoundEvents.CREEPER_PRIMED, SoundEvents.CHEST_OPEN, SoundEvents.VILLAGER_AMBIENT)) {
				var instance = new SimpleSoundInstance(sound, SoundSource.MASTER, 1, 1, RandomSource.create(), player.getX() + 3,
						player.getY(), player.getZ());
				overlay.onPlaySound(instance, test.minecraft.getSoundManager().getSoundEvent(sound.location()),
						Float.POSITIVE_INFINITY, false);
			}
		} catch (ReflectiveOperationException e) {
			throw new AssertionError(e);
		}
	}
}
