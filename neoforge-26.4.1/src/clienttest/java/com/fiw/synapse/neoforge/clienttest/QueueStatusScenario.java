package com.fiw.synapse.neoforge.clienttest;

import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;

import com.fiw.synapse.client.crafting.CraftingQueueScreen;
import com.fiw.synapse.crafting.queue.CraftingQueueContent;
import com.fiw.synapse.crafting.queue.CraftingQueueSyncPayload;
import com.fiw.synapse.crafting.queue.QueuedCraft;

import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.GenericStack;
import appeng.core.definitions.AEParts;

/**
 * Every line the Crafting Queue can say about its last job, with the longest names and numbers, beside
 * a full queue and busy CPUs. The server's own lines are tested on the server; this is how they look.
 */
final class QueueStatusScenario implements ClientScenario {
	private static final String KEY = "gui.applied_synapse.crafting_queue.status.";
	private static final String AMOUNT = "9,999,999";

	@Override
	public String name() {
		return "crafting_queue_status";
	}

	@Override
	public void run(TestClient test) {
		test.onServer(server -> {
			PartRig.build(server, AEParts.TERMINAL::asItem);
			server.overworld().setBlockAndUpdate(PartRig.CABLE, CraftingQueueContent.block.get().defaultBlockState());
		});
		test.waitTicks(20);
		ScreenChecks.openByUse(test, CraftingQueueScreen.class);
		test.waitClient("the queue online",
				() -> ((CraftingQueueScreen) test.minecraft.gui.screen()).getMenu().snapshot().get().online());

		Component item = new ItemStack(Items.CUT_COPPER_STAIRS.waxed().weathered()).getHoverName();
		Map<String, Object[]> examples = Map.of(
				"full", new Object[] { 1024 },
				"no_pattern", new Object[] { item },
				"bad_amount", new Object[] { AMOUNT },
				"queued", new Object[] { item, AMOUNT },
				"cancelled", new Object[] { item, AMOUNT },
				"started", new Object[] { item, AMOUNT },
				"waiting_power", new Object[] { item },
				"reason.missing_one", new Object[] { AMOUNT, item },
				"reason.missing_more", new Object[] { AMOUNT, item, 62 },
				"reason.too_big", new Object[] { "123456789012", "1073741824" });
		List<String> names = test.client(() -> Language.getInstance().getLanguageData().keySet().stream()
				.filter(key -> key.startsWith(KEY)).map(key -> key.substring(KEY.length()))
				.filter(name -> !name.equals("failed")).sorted().toList());
		test.check(names.size() > examples.size(), "the queue has no status lines");
		for (String name : names) {
			Component line = Component.translatable(KEY + name, examples.getOrDefault(name, new Object[0]));
			boolean reason = name.startsWith("reason.");
			Component status = reason ? Component.translatable(KEY + "failed", item, AMOUNT, line) : line;
			show(test, status, reason);
			ScreenChecks.shoot(test, name.replace('.', '_'));
			// The longest reasons are cut; the tooltip under the mouse has all of it.
			int[] at = test.client(() -> {
				var screen = (CraftingQueueScreen) test.minecraft.gui.screen();
				return new int[] { screen.getLeftPos() + 40, screen.getTopPos() + 175 };
			});
			test.input.move(at[0], at[1]);
			test.waitTicks(1);
			test.check(test.client(() -> LayoutChecks.uncut(test, status.getString())),
					"the player cannot read all of \"" + status.getString() + "\"");
		}
		ScreenChecks.close(test);
	}

	private static void show(TestClient test, Component status, boolean error) {
		test.client(() -> {
			var menu = ((CraftingQueueScreen) test.minecraft.gui.screen()).getMenu();
			var stairs = AEItemKey.of(Items.CUT_COPPER_STAIRS.waxed().weathered());
			menu.snapshot().receive(new CraftingQueueSyncPayload(menu.containerId, true, 128, 128, status, error,
					List.of(stairs), IntStream.rangeClosed(1, 64).mapToObj(i -> new QueuedCraft(i,
							new GenericStack(stairs, 9_999_999), 0, java.util.Optional.empty())).toList()));
		});
		test.waitTicks(2);
	}
}
