package com.fiw.synapse.neoforge.clienttest;

import java.util.UUID;

import com.fiw.synapse.client.security.CommunityLogScreen;
import com.fiw.synapse.client.security.CommunitySettingsScreen;
import com.fiw.synapse.client.security.CommunityTerminalScreen;
import com.fiw.synapse.community.CommunityContent;
import com.fiw.synapse.community.CommunityLogMenu;
import com.fiw.synapse.community.CommunityTerminalPart;
import com.fiw.synapse.core.security.DailyLimits;
import com.fiw.synapse.core.security.LogEntry;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.Items;

import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.AEKey;
import appeng.api.stacks.GenericStack;

/** A Community Terminal with 36 public items, the largest limits and a long log of long lines. */
final class FullCommunityScenario implements ClientScenario {
	private static final long MOST = 9_999_999;

	@Override
	public String name() {
		return "community_full";
	}

	@Override
	public void run(TestClient test) {
		test.onServer(server -> PartRig.build(server, CommunityContent.item));
		test.waitServer("the terminal on the network", server -> PartRig.part(server).getGridNode() != null
				&& PartRig.part(server).getGridNode().isActive());
		test.onServer(server -> {
			var terminal = (CommunityTerminalPart) PartRig.part(server);
			var items = BuiltInRegistries.ITEM.stream().filter(item -> item != Items.AIR)
					.limit(CommunityTerminalPart.PUBLIC_SLOTS).toList();
			for (int slot = 0; slot < items.size(); slot++) {
				terminal.publicConfig().setStack(slot, new GenericStack(AEItemKey.of(items.get(slot)), 1));
			}
			terminal.setLimits(new DailyLimits.Limits(MOST, MOST));
			long day = 86_400_000L;
			long now = System.currentTimeMillis();
			for (int i = 20; i > 0; i--) {
				terminal.record(LogEntry.<AEKey>move(now - i * day, UUID.randomUUID(), "ANameOf16Letters",
						i % 2 == 0 ? LogEntry.Action.TAKE : LogEntry.Action.INSERT,
						AEItemKey.of(Items.CUT_COPPER_STAIRS.waxed().weathered()), 1_234_567_890L));
			}
		});
		ScreenChecks.openByUse(test, CommunityTerminalScreen.class);
		press(test, "gui.applied_synapse.community_terminal.settings");
		test.waitClient("the settings", () -> test.minecraft.gui.screen() instanceof CommunitySettingsScreen);
		test.waitTicks(10);
		ScreenChecks.shoot(test, "settings");
		ScreenChecks.close(test);

		ScreenChecks.openByUse(test, CommunityTerminalScreen.class);
		press(test, "gui.applied_synapse.community_terminal.log");
		test.waitClient("twenty lines", () -> test.minecraft.gui.screen() instanceof CommunityLogScreen screen
				&& screen.getMenu().view.lines().size() == 20);
		// The owner has no limits, so the longest limit line has to come from here.
		test.client(() -> {
			var menu = ((CommunityLogScreen) test.minecraft.gui.screen()).getMenu();
			menu.view = new CommunityLogMenu.View(menu.view.lines(), MOST, MOST, MOST - 1, true);
		});
		ScreenChecks.shoot(test, "log");
		ScreenChecks.close(test);
	}

	private static void press(TestClient test, String key) {
		ScreenChecks.press(test, key);
	}
}
