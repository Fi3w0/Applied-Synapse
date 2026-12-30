package com.fiw.synapse.clienttest;

import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Set;

import org.lwjgl.glfw.GLFW;

import com.fiw.synapse.client.crafting.CraftingQueueScreen;
import com.fiw.synapse.client.filter.RuleFilterScreen;
import com.fiw.synapse.client.ring.RingScreen;
import com.fiw.synapse.client.ring.RingView;
import com.fiw.synapse.client.security.StationScreen;
import com.fiw.synapse.client.terminal.EmitterTerminalScreen;
import com.fiw.synapse.crafting.queue.CraftingQueueContent;
import com.fiw.synapse.filter.FilterContent;
import com.fiw.synapse.security.SecurityContent;
import com.fiw.synapse.security.SecurityStationBlockEntity;
import com.fiw.synapse.terminal.TerminalContent;

import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;

import appeng.core.definitions.AEParts;

/**
 * The Tab key goes through every button and field of our screens, as in Minecraft's own, and stays in none.
 * Screens with AE2's checkbox are left out: it drops the focus each time it is drawn, so Tab stays there.
 */
final class KeyboardScenario implements ClientScenario {
	private static final int PRESSES = 40;

	@Override
	public String name() {
		return "keyboard";
	}

	@Override
	public void run(TestClient test) {
		List<String> faults = new ArrayList<>();
		test.onServer(RingScenario::build);
		test.waitServer("the access point online", server -> RingScenario.accessPoint(server).isActive());
		test.onServer(RingScenario::equip);
		test.waitClient("the ring", () -> RingView.status().worn() && RingView.status().network() != null);
		test.input.key(GLFW.GLFW_KEY_N);
		test.waitClient("the ring screen", () -> test.minecraft.screen instanceof RingScreen);
		test.waitTicks(20);
		walk(test, faults);

		PartRig.swap(test, AEParts.TERMINAL::asItem);
		block(test, CraftingQueueContent.block.get(), CraftingQueueScreen.class, faults);
		block(test, SecurityContent.block.get(), StationScreen.class, faults);
		PartRig.swap(test, TerminalContent.emitterTerminal);
		look(test, EmitterTerminalScreen.class, faults);
		test.onServer(server -> PartRig.hold(server, new ItemStack(FilterContent.item.get())));
		look(test, RuleFilterScreen.class, faults);
		test.check(faults.isEmpty(), String.join("; ", faults));
	}

	private static void block(TestClient test, Block block, Class<? extends Screen> screen, List<String> faults) {
		test.onServer(server -> {
			server.overworld().setBlockAndUpdate(PartRig.CABLE, block.defaultBlockState());
			if (server.overworld().getBlockEntity(PartRig.CABLE) instanceof SecurityStationBlockEntity station) {
				station.placedBy(PartRig.player(server));
			}
		});
		look(test, screen, faults);
	}

	private static void look(TestClient test, Class<? extends Screen> screen, List<String> faults) {
		test.waitTicks(20);
		ScreenChecks.openByUse(test, screen);
		walk(test, faults);
	}

	/** A text field that cannot be typed in now. Minecraft leaves those out. */
	private static boolean isLocked(AbstractWidget widget) {
		if (!(widget instanceof EditBox)) {
			return false;
		}
		try {
			var editable = EditBox.class.getDeclaredField("isEditable");
			editable.setAccessible(true);
			return !editable.getBoolean(widget);
		} catch (ReflectiveOperationException e) {
			throw new IllegalStateException(e);
		}
	}

	private static void walk(TestClient test, List<String> faults) {
		test.input.move(1, 1);
		Set<GuiEventListener> reached = Collections.newSetFromMap(new IdentityHashMap<>());
		for (int i = 0; i < PRESSES; i++) {
			test.input.key(GLFW.GLFW_KEY_TAB);
			reached.add(test.client(() -> test.minecraft.screen.getFocused()));
		}
		String last = name(test.client(() -> test.minecraft.screen.getFocused()));
		String screen = test.client(() -> test.minecraft.screen.getClass().getSimpleName());
		test.client(() -> {
			for (var child : test.minecraft.screen.children()) {
				if (child instanceof AbstractWidget widget && widget.visible && widget.active && !reached.contains(child)
						&& !isLocked(widget)) {
					faults.add(screen + ": Tab never gets to " + name(child) + ", it ends on " + last);
				}
			}
		});
		ScreenChecks.close(test);
	}

	private static String name(GuiEventListener child) {
		return child.getClass().getSimpleName()
				+ (child instanceof AbstractWidget widget ? " \"" + widget.getMessage().getString() + "\"" : "");
	}
}
