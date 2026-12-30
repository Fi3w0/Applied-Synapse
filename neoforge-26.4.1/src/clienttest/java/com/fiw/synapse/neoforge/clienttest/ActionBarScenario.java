package com.fiw.synapse.neoforge.clienttest;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.fiw.synapse.admin.FeatureToggleManager;
import com.fiw.synapse.client.DeviceMarker;
import com.fiw.synapse.core.admin.FeatureId;
import com.fiw.synapse.ring.RingCard;
import com.fiw.synapse.ring.RingContent;
import com.fiw.synapse.ring.RingStatus;
import com.fiw.synapse.ring.Waypoint;

import net.minecraft.client.gui.Hud;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;

/**
 * Every message of ours over the hotbar, with long names and far places, in the smallest window.
 * Minecraft draws it on one line and never wraps it, so what is wider than the window is lost on both sides.
 */
final class ActionBarScenario implements ClientScenario {
	private static final String PLAYER = "ANameOf16Letters";
	private static final int FAR = -29_999_999;
	/** Shown in chat, which wraps, or part of another text. */
	private static final Set<String> ELSEWHERE = Set.of("message.applied_synapse.security.cut",
			"message.applied_synapse.device.place", "message.applied_synapse.device.hint",
			"message.applied_synapse.device.shown", "message.applied_synapse.device.elsewhere",
			"message.applied_synapse.p2p_manager.other_network",
			"message.applied_synapse.admin.disabled", "ring.applied_synapse.offline");

	@Override
	public String name() {
		return "action_bar";
	}

	@Override
	public void run(TestClient test) {
		int width = test.client(() -> test.minecraft.getWindow().getWidth());
		int height = test.client(() -> test.minecraft.getWindow().getHeight());
		test.onServer(server -> PartRig.build(server, appeng.core.definitions.AEParts.TERMINAL::asItem));
		try {
			SmallWindowScenario.resize(test, 640, 480);
			List<String> faults = new ArrayList<>();
			for (Component message : test.client(ActionBarScenario::messages)) {
				test.client(() -> test.minecraft.player.sendOverlayMessage(message));
				read(test, faults);
			}
			String longName = "A name as long as the anvil lets a player make it, 50";
			for (var dimension : List.of(Level.OVERWORLD, Level.NETHER)) {
				test.client(() -> DeviceMarker.show(longName, GlobalPos.of(dimension, new BlockPos(FAR, -64, FAR))));
				String shown = read(test, faults);
				test.check(shown.startsWith("A n") && shown.contains(Integer.toString(FAR)),
						"the name or the place is missing: " + shown);
				test.screenshot("device_" + dimension.identifier().getPath());
			}
			test.check(faults.isEmpty(), "action bar: " + String.join("; ", faults));
		} finally {
			SmallWindowScenario.resize(test, width, height);
		}
	}

	private static String read(TestClient test, List<String> faults) {
		return test.client(() -> {
			Component message = shown(test);
			String text = message.getString();
			int wide = test.minecraft.font.width(message);
			int room = test.minecraft.getWindow().getGuiScaledWidth();
			if (wide > room) {
				faults.add("\"" + text + "\" is " + wide + " wide in a window of " + room);
			}
			if (FeatureId.allIds().stream().anyMatch(id -> id.contains("_") && text.contains(id))) {
				faults.add("\"" + text + "\" shows an id");
			}
			return text;
		});
	}

	private static List<Component> messages() {
		Component card = new ItemStack(RingContent.card(RingCard.QUICK_DEPOSIT)).getHoverName();
		Component item = new ItemStack(Items.CUT_COPPER_STAIRS.waxed().weathered()).getHoverName();
		Component pylon = Component.translatable("block.applied_synapse.charging_pylon");
		Map<String, Object[]> examples = Map.ofEntries(
				Map.entry("message.applied_synapse.security.denied", new Object[] { PLAYER }),
				Map.entry("message.applied_synapse.security.lockdown_denied", new Object[] { PLAYER }),
				Map.entry("message.applied_synapse.security.not_owner", new Object[] { PLAYER }),
				Map.entry("message.applied_synapse.crafting_queue.added", new Object[] { item }),
				Map.entry("message.applied_synapse.network_scanner.linked", new Object[] { FAR, -64, FAR }),
				Map.entry("ring.applied_synapse.deposited", new Object[] { 1728 }),
				Map.entry("ring.applied_synapse.deposit.partly", new Object[] { 1728 }),
				Map.entry("ring.applied_synapse.waypoints_full", new Object[] { Waypoint.MAX }),
				Map.entry("ring.applied_synapse.loadout.saved", new Object[] { 9 }),
				Map.entry("ring.applied_synapse.loadout.refilled", new Object[] { 1728 }),
				Map.entry("ring.applied_synapse.loadout.missing", new Object[] { item }),
				Map.entry("ring.applied_synapse.deposit.no_card", new Object[] { card }),
				Map.entry("ring.applied_synapse.deposit.off", new Object[] { card }),
				Map.entry("block.applied_synapse.charging_pylon.online", new Object[] { pylon, 64 }),
				Map.entry("block.applied_synapse.charging_pylon.offline", new Object[] { pylon, 64 }));
		List<Component> messages = new ArrayList<>();
		var texts = Language.getInstance().getLanguageData();
		for (String key : texts.keySet()) {
			boolean ours = key.startsWith("message.applied_synapse.") || key.startsWith("ring.applied_synapse.")
					|| examples.containsKey(key) || key.equals("item.applied_synapse.encrypted_cell.not_yours");
			if (!ours || key.contains(".anchor_checker.") || ELSEWHERE.contains(key)) {
				continue;
			}
			if (texts.get(key).contains("%") && !examples.containsKey(key)) {
				throw new AssertionError("give " + key + " an example here, or say that it is not an action bar message");
			}
			messages.add(Component.translatable(key, examples.getOrDefault(key, new Object[0])));
		}
		for (RingStatus status : RingStatus.values()) {
			messages.add(Component.translatable("ring.applied_synapse.offline", status.text()));
		}
		for (String feature : FeatureId.allIds()) {
			messages.add(FeatureToggleManager.disabledMessage(feature));
		}
		return messages;
	}

	/** What the game holds for the action bar; it keeps the text to itself. */
	private static Component shown(TestClient test) {
		try {
			Field text = Hud.class.getDeclaredField("overlayMessageString");
			text.setAccessible(true);
			return (Component) text.get(test.minecraft.gui.hud);
		} catch (ReflectiveOperationException e) {
			throw new AssertionError(e);
		}
	}
}
