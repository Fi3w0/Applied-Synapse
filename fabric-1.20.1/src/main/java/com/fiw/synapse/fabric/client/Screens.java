package com.fiw.synapse.fabric.client;

import com.fiw.synapse.client.ring.FeedScreen;
import com.fiw.synapse.bus.BusContent;
import com.fiw.synapse.card.CardContent;
import com.fiw.synapse.client.HarvestPlaneScreen;
import com.fiw.synapse.client.StockKeeperScreen;
import com.fiw.synapse.client.bus.RuleBusScreen;
import com.fiw.synapse.client.card.RegulatorScreen;
import com.fiw.synapse.client.crafting.CraftingQueueScreen;
import com.fiw.synapse.client.crafting.CraftingWatchdogScreen;
import com.fiw.synapse.client.emitter.AnalogLevelEmitterScreen;
import com.fiw.synapse.client.filter.RuleFilterScreen;
import com.fiw.synapse.client.p2p.P2PManagerScreen;
import com.fiw.synapse.client.ring.RingScreen;
import com.fiw.synapse.client.security.CommunityLogScreen;
import com.fiw.synapse.client.security.CommunitySettingsScreen;
import com.fiw.synapse.client.security.CommunityTerminalScreen;
import com.fiw.synapse.client.security.StationScreen;
import com.fiw.synapse.client.terminal.EmitterTerminalScreen;
import com.fiw.synapse.community.CommunityContent;
import com.fiw.synapse.crafting.WatchdogContent;
import com.fiw.synapse.crafting.queue.CraftingQueueContent;
import com.fiw.synapse.emitter.EmitterContent;
import com.fiw.synapse.farming.FarmingContent;
import com.fiw.synapse.farming.HarvestPlaneMenu;
import com.fiw.synapse.filter.FilterContent;
import com.fiw.synapse.p2p.P2PContent;
import com.fiw.synapse.ring.RingContent;
import com.fiw.synapse.security.SecurityContent;
import com.fiw.synapse.stock.StockContent;
import com.fiw.synapse.terminal.TerminalContent;

import net.minecraft.client.gui.screens.MenuScreens;

import appeng.init.client.InitScreens;

/** The screen of each menu, most of them styled by a file under assets/ae2/screens. */
final class Screens {
	/** AE2 reads screen styles from its own namespace only. */
	private static final String STYLES = "/screens/applied_synapse/";

	static void register() {
		InitScreens.register(StockContent.menu.get(), StockKeeperScreen::new, STYLES + "stock_keeper.json");
		InitScreens.register(FilterContent.menu.get(), RuleFilterScreen::new, STYLES + "rule_filter.json");
		InitScreens.register(FilterContent.busMenu.get(), RuleFilterScreen::new, STYLES + "rule_filter.json");
		InitScreens.register(CardContent.regulatorMenu.get(), RegulatorScreen::new, STYLES + "regulator.json");
		InitScreens.register(RingContent.feedMenu.get(), FeedScreen::new, STYLES + "auto_feed.json");
		InitScreens.register(RingContent.ringFeedMenu.get(), FeedScreen::new, STYLES + "auto_feed.json");
		InitScreens.register(CardContent.busRegulatorMenu.get(), RegulatorScreen::new, STYLES + "regulator.json");
		InitScreens.register(TerminalContent.emitterMenu.get(), EmitterTerminalScreen::new, STYLES + "emitter_terminal.json");
		InitScreens.register(P2PContent.managerMenu.get(), P2PManagerScreen::new, STYLES + "p2p_manager.json");
		InitScreens.register(CraftingQueueContent.menu.get(), CraftingQueueScreen::new, STYLES + "crafting_queue.json");
		InitScreens.register(BusContent.menu.get(), RuleBusScreen::new, STYLES + "rule_bus.json");
		InitScreens.<HarvestPlaneMenu, HarvestPlaneScreen>register(FarmingContent.menu.get(), HarvestPlaneScreen::new,
				HarvestPlaneScreen.STYLE);
		InitScreens.register(WatchdogContent.menu.get(), CraftingWatchdogScreen::new, STYLES + "crafting_watchdog.json");
		InitScreens.register(EmitterContent.menu.get(), AnalogLevelEmitterScreen::new, STYLES + "analog_level_emitter.json");
		InitScreens.register(CommunityContent.menu.get(), CommunityTerminalScreen::new, STYLES + "community_terminal.json");
		InitScreens.register(CommunityContent.settingsMenu.get(), CommunitySettingsScreen::new,
				STYLES + "community_settings.json");
		InitScreens.register(CommunityContent.logMenu.get(), CommunityLogScreen::new, STYLES + "community_log.json");
		MenuScreens.register(SecurityContent.menu.get(), StationScreen::new);
		MenuScreens.register(RingContent.menu.get(), RingScreen::new);
	}

	private Screens() {
	}
}
