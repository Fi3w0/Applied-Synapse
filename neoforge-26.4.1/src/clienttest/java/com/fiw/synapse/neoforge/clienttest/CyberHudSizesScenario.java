package com.fiw.synapse.neoforge.clienttest;

import java.util.Locale;

import com.fiw.synapse.client.hud.HudSettings;
import com.fiw.synapse.client.ring.RingView;
import com.fiw.synapse.ring.CraftDonePayload;

import net.minecraft.network.chat.Component;

import com.mojang.blaze3d.platform.InputConstants;

import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.GenericStack;
import appeng.core.definitions.AEItems;

/** The cyber HUD at GUI scales 1 to 4 and in the smallest window Minecraft supports. */
final class CyberHudSizesScenario implements ClientScenario {
	@Override
	public String name() {
		return "cyber_hud_sizes";
	}

	@Override
	public void run(TestClient test) {
		int width = test.client(() -> test.minecraft.getWindow().getWidth());
		int height = test.client(() -> test.minecraft.getWindow().getHeight());
		CyberHudScenario.wear(test);
		CyberHudScenario.command(test, "gamerule minecraft:show_advancement_messages false");
		test.client(() -> test.minecraft.gui.hud.getChat().clearMessages(true));
		test.waitClient("the end of the start", () -> RingView.bootElapsed() < 0);
		try {
			// Scale 4 needs this much; Minecraft gives no more than fits.
			window(test, 1280, 960);
			for (int scale = 1; scale <= 4; scale++) {
				scale(test, scale);
				test.screenshot("scale_" + scale);
				if (scale > 1) {
					everything(test, "scale_" + scale);
				}
			}
			window(test, 640, 480);
			scale(test, 2);
			test.screenshot("small_window");
			everything(test, "small_window");
			CyberHudScenario.command(test, "damage @s 1");
			window(test, 1280, 480);
			test.screenshot("wide_window");
			window(test, 480, 700);
			scale(test, 1);
			test.screenshot("tall_window");
		} finally {
			scale(test, 2);
			window(test, width, height);
		}
	}

	/** All of it at once, in both layouts, with the notice that takes the most room and the chat open. */
	private static void everything(TestClient test, String name) {
		test.input.hold(InputConstants.KEY_LALT, true);
		for (HudSettings.Panels panels : HudSettings.Panels.values()) {
			if (HudSettings.current.get().panels() != panels) {
				CyberHudScenario.panels(test, panels);
			}
			test.waitTicks(12);
			test.screenshot(name + "_all_" + panels.name().toLowerCase(Locale.ROOT));
			test.onServer(server -> CraftDonePayload.send(PartRig.player(server),
					RingScenario.accessPoint(server).getGrid(),
					new GenericStack(AEItemKey.of(AEItems.ENGINEERING_PROCESSOR.asItem()), 64)));
			test.waitTicks(15);
			test.screenshot(name + "_notice_" + panels.name().toLowerCase(Locale.ROOT));
			test.client(() -> {
				for (int i = 1; i <= 12; i++) {
					test.minecraft.gui.hud.getChat().addClientSystemMessage(
							Component.literal("<Steve> Message " + i + " that is long enough to wrap in a small window"));
				}
			});
			test.input.key(InputConstants.KEY_T);
			test.screenshot(name + "_chat_" + panels.name().toLowerCase(Locale.ROOT));
			test.input.key(InputConstants.KEY_ESCAPE);
			test.client(() -> test.minecraft.gui.hud.getChat().clearMessages(true));
			test.input.hold(InputConstants.KEY_LALT, true);
			test.waitTicks(50);
		}
		test.input.hold(InputConstants.KEY_LALT, false);
		CyberHudScenario.panels(test, HudSettings.Panels.CORNERS);
	}

	private static void scale(TestClient test, int scale) {
		test.client(() -> {
			test.minecraft.options.guiScale().set(scale);
			test.minecraft.resizeGui();
		});
		test.waitTicks(5);
	}

	private static void window(TestClient test, int width, int height) {
		test.client(() -> test.minecraft.getWindow().setWindowed(width, height));
		test.waitClient("a window of " + width + " by " + height,
				() -> test.minecraft.getWindow().getWidth() == width
						&& test.minecraft.getWindow().getHeight() == height);
		test.waitTicks(5);
	}
}
