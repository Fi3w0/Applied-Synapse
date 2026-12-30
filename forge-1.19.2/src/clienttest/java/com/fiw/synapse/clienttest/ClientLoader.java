package com.fiw.synapse.clienttest;

import com.mojang.blaze3d.vertex.PoseStack;
import org.jetbrains.annotations.Nullable;

import com.fiw.synapse.AppliedSynapse;
import com.fiw.synapse.forge.ring.RingAttachments;
import com.fiw.synapse.ring.RingLookData;

import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.world.entity.player.Player;

import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.ForgeHooksClient;
import net.minecraftforge.client.ConfigScreenHandler;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.common.Mod;

/** What the client tests need from Forge. The other loader's module has a class of the same name and methods. */
@Mod.EventBusSubscriber(modid = AppliedSynapse.MOD_ID, value = Dist.CLIENT)
final class ClientLoader {
	/** Set by {@link GpuMeter} while it measures: run around everything the game draws in one frame. */
	@Nullable
	static Runnable beforeFrame;
	@Nullable
	static Runnable afterFrame;

	@SubscribeEvent
	static void tick(TickEvent.ClientTickEvent event) {
		if (event.phase == TickEvent.Phase.END) {
			ClientTestMod.tick();
		}
	}

	@SubscribeEvent
	static void frame(TickEvent.RenderTickEvent event) {
		Runnable meter = event.phase == TickEvent.Phase.START ? beforeFrame : afterFrame;
		if (meter != null) {
			meter.run();
		}
	}

	/** What the Config button of the mod list opens, or null without one. */
	@Nullable
	static Screen configScreen(Minecraft minecraft) {
		var mod = ModList.get().getModContainerById(AppliedSynapse.MOD_ID).orElseThrow();
		return ConfigScreenHandler.getScreenFactoryFor(mod.getModInfo())
				.map(factory -> factory.apply(minecraft, null)).orElse(null);
	}

	/** A screen as the game draws it in a frame, with what mods add before and after it. */
	static void drawScreen(Screen screen, PoseStack pose, int mouseX, int mouseY) {
		ForgeHooksClient.drawScreen(screen, pose, mouseX, mouseY, 0);
	}

	/** The number of the keyboard key it is on. */
	static int key(KeyMapping key) {
		return key.getKey().getValue();
	}

	/** Whether one press would mean both keys. */
	static boolean samePress(KeyMapping key, KeyMapping other) {
		return key.getKey().equals(other.getKey()) && key.getKeyModifier() == other.getKeyModifier()
				&& (key.getKeyConflictContext().conflicts(other.getKeyConflictContext())
						|| other.getKeyConflictContext().conflicts(key.getKeyConflictContext()));
	}

	static void setLook(Player player, RingLookData look) {
		player.getCapability(RingAttachments.CAPABILITY).ifPresent(data -> data.setLook(look));
	}

	private ClientLoader() {
	}
}
