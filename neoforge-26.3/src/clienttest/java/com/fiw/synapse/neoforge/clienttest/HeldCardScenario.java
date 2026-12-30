package com.fiw.synapse.neoforge.clienttest;

import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.Supplier;

import net.minecraft.client.gui.screens.Screen;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import com.mojang.blaze3d.platform.InputConstants;

/**
 * A player holds a card, right-clicks the air, the card's screen opens inside the window,
 * and an optional step checks one control against the server. An optional setup builds what
 * the card needs and prepares the stack (a P2P Manager Card is bound to a network first).
 */
final class HeldCardScenario implements ClientScenario {
	private final String name;
	private final Supplier<Item> item;
	private final Class<? extends Screen> screen;
	private final Consumer<TestClient> step;
	private final BiConsumer<MinecraftServer, ItemStack> setup;

	HeldCardScenario(String name, Supplier<Item> item, Class<? extends Screen> screen, Consumer<TestClient> step) {
		this(name, item, screen, step, null);
	}

	HeldCardScenario(String name, Supplier<Item> item, Class<? extends Screen> screen, Consumer<TestClient> step,
			BiConsumer<MinecraftServer, ItemStack> setup) {
		this.name = name;
		this.item = item;
		this.screen = screen;
		this.step = step;
		this.setup = setup;
	}

	@Override
	public String name() {
		return name;
	}

	@Override
	public void run(TestClient test) {
		test.onServer(server -> {
			ItemStack stack = new ItemStack(item.get());
			if (setup != null) {
				setup.accept(server, stack);
			}
			PartRig.lookAt(server, -60.0F);
			var player = PartRig.player(server);
			player.getInventory().setSelectedSlot(0);
			player.getInventory().setItem(0, stack);
		});
		test.waitClient("the card in hand", () -> test.minecraft.player.getMainHandItem().is(item.get()));
		test.input.click(TestInput.RIGHT);
		test.waitClient(screen.getSimpleName(), () -> screen.isInstance(test.minecraft.gui.screen()));
		test.waitTicks(5);
		ScreenChecks.insideWindow(test);
		if (step != null) {
			step.accept(test);
		}
		test.input.move(1, 1);
		test.screenshot("open");
		test.input.key(InputConstants.KEY_ESCAPE);
		test.waitClient("the screen to close", () -> test.minecraft.gui.screen() == null);
	}
}
