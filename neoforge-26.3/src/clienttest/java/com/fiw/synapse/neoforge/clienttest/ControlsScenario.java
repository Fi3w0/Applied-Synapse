package com.fiw.synapse.neoforge.clienttest;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.client.KeyMapping;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.events.ContainerEventHandler;
import net.minecraft.client.gui.screens.options.controls.KeyBindsList;
import net.minecraft.client.gui.screens.options.controls.KeyBindsScreen;
import net.minecraft.client.renderer.state.gui.GuiRenderState;
import net.minecraft.client.resources.language.I18n;

/** Our keys in Minecraft's Key Binds screen: no name under a button, and no default another key has. */
final class ControlsScenario implements ClientScenario {
	@Override
	public String name() {
		return "controls";
	}

	@Override
	public void run(TestClient test) {
		test.client(() -> test.minecraft.gui.setScreen(new KeyBindsScreen(null, test.minecraft.options)));
		test.waitTicks(5);
		List<String> faults = new ArrayList<>();
		List<String> names = new ArrayList<>();
		for (KeyMapping key : test.minecraft.options.keyMappings) {
			if (!key.getName().startsWith("key.applied_synapse.")) {
				continue;
			}
			names.add(I18n.get(key.getName()));
			for (KeyMapping other : test.minecraft.options.keyMappings) {
				// Minecraft's debug keys only work with F3 held down, these of JourneyMap only on its open map.
				if (other != key && !key.isUnbound() && !other.getName().startsWith("key.debug.")
						&& !other.getName().startsWith("key.journeymap.fullscreen_")
						&& key.getKey().equals(other.getKey()) && key.getKeyModifier() == other.getKeyModifier()
						&& (key.getKeyConflictContext().conflicts(other.getKeyConflictContext())
								|| other.getKeyConflictContext().conflicts(key.getKeyConflictContext()))) {
					faults.add(key.getName() + " has the default key of " + other.getName());
				}
			}
		}
		test.check(names.size() >= 8, "only these keys of ours are registered: " + names);
		List<String> seen = new ArrayList<>();
		for (int page = 0; page < 40 && seen.size() < names.size(); page++) {
			int scroll = page * 60;
			test.client(() -> list(test).setScrollAmount(scroll));
			test.waitTicks(2);
			int before = seen.size();
			test.client(() -> read(test, names, seen, faults));
			if (seen.size() > before) {
				test.screenshot("keys_" + page);
			}
		}
		test.check(seen.size() == names.size(), "found only " + seen + " of " + names);
		test.check(faults.isEmpty(), String.join("; ", faults));
		test.client(() -> test.minecraft.gui.setScreen(null));
	}

	private static KeyBindsList list(TestClient test) {
		return (KeyBindsList) test.minecraft.gui.screen().children().stream().filter(KeyBindsList.class::isInstance)
				.findFirst().orElseThrow();
	}

	private static void read(TestClient test, List<String> names, List<String> seen, List<String> faults) {
		var state = new GuiRenderState();
		test.minecraft.gui.screen().extractRenderState(new GuiGraphicsExtractor(test.minecraft, state, 1, 1), 1, 1, 0);
		List<AbstractWidget> buttons = list(test).children().stream().map(ContainerEventHandler.class::cast)
				.flatMap(row -> row.children().stream()).filter(AbstractWidget.class::isInstance)
				.map(AbstractWidget.class::cast).toList();
		for (LayoutChecks.Box text : LayoutChecks.texts(state)) {
			// A row half scrolled away is read on the next page.
			if (!names.contains(text.what()) || seen.contains(text.what()) || text.bottom() - text.top() < 8) {
				continue;
			}
			seen.add(text.what());
			if (text.left() < 0) {
				faults.add(text + " leaves the window");
			}
			for (AbstractWidget button : buttons) {
				var box = new LayoutChecks.Box("button " + button.getMessage().getString(), button.getX(), button.getY(),
						button.getRight(), button.getBottom());
				if (text.touches(box)) {
					faults.add(text + " runs under " + box);
				}
			}
		}
	}
}
