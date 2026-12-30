package com.fiw.synapse.clienttest;

import org.jetbrains.annotations.Nullable;

import com.fiw.synapse.client.config.ConfigFilesScreen;
import com.fiw.synapse.fabric.ring.RingAttachments;
import com.fiw.synapse.ring.RingLookData;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;

import com.mojang.blaze3d.vertex.PoseStack;

import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.world.entity.player.Player;

/** What the client tests need from Fabric. The other loader's module has a class of the same name and methods. */
public final class ClientLoader implements ClientModInitializer {
	/** Set by {@link GpuMeter} while it measures: run around everything the game draws in one frame. */
	@Nullable
	static Runnable beforeFrame;
	@Nullable
	static Runnable afterFrame;

	@Override
	public void onInitializeClient() {
		ClientTickEvents.END_CLIENT_TICK.register(client -> ClientTestMod.tick());
	}

	/** Called by the test mixin into the game's drawing. */
	public static void frame(boolean start) {
		Runnable meter = start ? beforeFrame : afterFrame;
		if (meter != null) {
			meter.run();
		}
	}

	/** What Mod Menu's button for this mod opens. */
	@Nullable
	static Screen configScreen(Minecraft minecraft) {
		return new ConfigFilesScreen(null);
	}

	/** A screen as the game draws it in a frame, with what mods add before and after it. */
	static void drawScreen(Screen screen, PoseStack pose, int mouseX, int mouseY) {
		ScreenEvents.beforeRender(screen).invoker().beforeRender(screen, pose, mouseX, mouseY, 0);
		screen.render(pose, mouseX, mouseY, 0);
		ScreenEvents.afterRender(screen).invoker().afterRender(screen, pose, mouseX, mouseY, 0);
	}

	/** The number of the keyboard key it is on. */
	static int key(KeyMapping key) {
		return KeyBindingHelper.getBoundKeyOf(key).getValue();
	}

	/** Whether one press would mean both keys. Two of ours share H and tell each other apart by Shift. */
	static boolean samePress(KeyMapping key, KeyMapping other) {
		return key.same(other);
	}

	static void setLook(Player player, RingLookData look) {
		RingAttachments.setLook(player, look);
	}
}
