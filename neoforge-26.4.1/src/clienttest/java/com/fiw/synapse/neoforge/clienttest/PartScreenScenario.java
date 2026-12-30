package com.fiw.synapse.neoforge.clienttest;

import java.util.function.Consumer;
import java.util.function.Supplier;

import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;

import com.mojang.blaze3d.platform.InputConstants;

import net.minecraft.world.item.Item;

/**
 * A player right-clicks a cable part on a powered network, its screen opens, every widget
 * sits inside the window, and an optional step checks one control against the server.
 * Leaves a screenshot named after the scenario.
 */
final class PartScreenScenario implements ClientScenario {
	private final String name;
	private final Supplier<? extends Item> part;
	private final Class<? extends Screen> screen;
	private final Consumer<TestClient> step;

	PartScreenScenario(String name, Supplier<? extends Item> part, Class<? extends Screen> screen,
			Consumer<TestClient> step) {
		this.name = name;
		this.part = part;
		this.screen = screen;
		this.step = step;
	}

	@Override
	public String name() {
		return name;
	}

	@Override
	public void run(TestClient test) {
		test.onServer(server -> PartRig.build(server, part));
		test.waitServer("the part on the network", server -> PartRig.part(server) != null
				&& PartRig.part(server).getGridNode() != null && PartRig.part(server).getGridNode().isActive());
		test.waitTicks(10);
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

	/** Clicks the n-th text field of the open screen, replaces its text and presses Enter. */
	static void type(TestClient test, int field, String text) {
		fill(test, field, text);
		test.input.key(InputConstants.KEY_RETURN);
	}

	/** Clicks the n-th text field of the open screen and replaces its text, without Enter. */
	static void fill(TestClient test, int field, String text) {
		int[] at = test.client(() -> {
			EditBox box = ScreenChecks.fields(test).get(field);
			return new int[] { box.getX() + 4, box.getY() + 4 };
		});
		test.input.clickAt(at[0], at[1]);
		test.waitClient("focus on field " + field, () -> ScreenChecks.fields(test).get(field).isFocused());
		test.input.key(InputConstants.KEY_END);
		int length = test.client(() -> ScreenChecks.fields(test).get(field).getValue().length());
		for (int i = 0; i < length; i++) {
			test.input.key(InputConstants.KEY_BACKSPACE);
		}
		test.input.type(text);
	}

}
