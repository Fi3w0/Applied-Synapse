package com.fiw.synapse.neoforge.clienttest;

import java.util.List;

import com.fiw.synapse.bus.BusContent;
import com.fiw.synapse.card.CardContent;
import com.fiw.synapse.client.HarvestPlaneScreen;
import com.fiw.synapse.client.bus.RuleBusScreen;
import com.fiw.synapse.client.card.RegulatorScreen;
import com.fiw.synapse.client.crafting.CraftingWatchdogScreen;
import com.fiw.synapse.client.emitter.AnalogLevelEmitterScreen;
import com.fiw.synapse.client.filter.RuleFilterScreen;
import com.fiw.synapse.client.p2p.P2PManagerScreen;
import com.fiw.synapse.client.terminal.EmitterTerminalScreen;
import com.fiw.synapse.crafting.CraftingWatchdogPart;
import com.fiw.synapse.crafting.WatchdogContent;
import com.fiw.synapse.emitter.AnalogLevelEmitterPart;
import com.fiw.synapse.emitter.EmitterContent;
import com.fiw.synapse.farming.FarmingContent;
import com.fiw.synapse.filter.FilterContent;
import com.fiw.synapse.grid.GridLink;
import com.fiw.synapse.p2p.P2PContent;
import com.fiw.synapse.p2p.P2PManagerCardItem;
import com.fiw.synapse.terminal.TerminalContent;

import appeng.core.definitions.AEParts;

/** Every client scenario. A new part adds its class here. */
final class Scenarios {
	static List<ClientScenario> all() {
		return List.of(new MenuTooltipsScenario(), new StockKeeperScenario(), new RingScenario(), new FoodPageScenario(), new RingSlotScenario(), new RemoteScenario(), new RemoteDevicesScenario(), new RemotePairScenario(),
				new DuoHostScenario(false), new DuoGuestScenario(false), new DuoHostScenario(true), new DuoGuestScenario(true),
				new JadeScenario(), new JeiScenario(), new JeiRecipesScenario(), new MapModScenario(),
				new CyberHudScenario(), new CyberHudSizesScenario(), new HudNeighboursScenario(), new HudCrowdScenario(), new AdvancementsScenario(), new AppleSkinScenario(), new HudAimScenario(), new RingWithoutHudCardScenario(),
				new RingNoticesScenario(), new HudConfigScenario(), new ConfigScreenScenario(),
				new PartScreenScenario("analog_level_emitter", EmitterContent.item, AnalogLevelEmitterScreen.class,
						test -> {
							PartScreenScenario.type(test, 1, "5*100");
							test.waitServer("upper bound 500",
									server -> ((AnalogLevelEmitterPart) PartRig.part(server)).upper() == 500);
						}),
				new PartScreenScenario("crafting_watchdog", WatchdogContent.item, CraftingWatchdogScreen.class,
						test -> {
							PartScreenScenario.type(test, 0, "40+5");
							test.waitServer("45 seconds",
									server -> ((CraftingWatchdogPart) PartRig.part(server)).seconds() == 45);
						}),
				new PartScreenScenario("rule_import_bus", BusContent.importBus, RuleBusScreen.class, null),
				new PartScreenScenario("rule_export_bus", BusContent.exportBus, RuleBusScreen.class, null),
				new PartScreenScenario("rule_storage_bus", BusContent.storageBus, RuleBusScreen.class, null),
				new PartScreenScenario("harvesting_plane", () -> FarmingContent.plane.get().asItem(),
						HarvestPlaneScreen.class, test -> {
							int[] line = test.client(() -> {
								var screen = (HarvestPlaneScreen) test.minecraft.screen;
								return new int[] { screen.getGuiLeft() + 16, screen.getGuiTop() + 26 };
							});
							test.input.move(line[0], line[1]);
							test.waitTicks(20);
							test.screenshot("card_tip");
						}),
				new PlaneRowScenario(),
				new PartScreenScenario("emitter_terminal", TerminalContent.emitterTerminal, EmitterTerminalScreen.class,
						null),
				new CraftingQueueScenario(), new CraftConfirmScenario(),
				new FullQueueScenario(), new FullEmittersScenario(), new FullTunnelsScenario(),
				new FullRulesScenario(), new FullPartsScenario(), new BusCardsScenario(), new SmallWindowScenario(),
				new SmallWindowFullScenario(), new BusPriorityScenario(), new HelpButtonsScenario(),
				new OddNumbersScenario(), new ControlsScenario(), new PartSidesScenario(),
				new OfflineScreensScenario(), new FullStockScenario(), new FullRingScenario(),
				new FullPlaneScenario(), new FullCommunityScenario(), new ItemTooltipsScenario(), new UsedItemTooltipsScenario(),
				new WorldMarksScenario(), new WorldChangeScenario(), new KeyboardScenario(), new ActionBarScenario(), new QueueStatusScenario(),
				new RuleStatesScenario(),
				new StandstillScenario(), new MachineStatesScenario(),
				new PartLooksScenario(),
				new SecurityScenario(),
				new ScannerScenario(),
				new ExtrasScenario(),
				new LongLabelsScenario(), new PlushLookScenario(), new PlushBurstScenario(),
				new HoloLookScenario(), new RingLookScenario(), new WrenchLookScenario(),
				new StationLookScenario(), new StyleLookScenario(),
				new TextureAuditScenario(),
				new GuideScenario("guide", "en_us"), new GuideScenario("guide_es", "es_es"), new ShowcaseScenario(), new PageClipsScenario(false), new PageClipsScenario(true), new TreeFarmScenario(), new GuideFarmScenario(),
				new PerfScenario(), new GpuScenario(),
				new HeldCardScenario("p2p_manager_card", P2PContent.managerCard, P2PManagerScreen.class, null,
						(server, card) -> {
							PartRig.build(server, AEParts.ME_P2P_TUNNEL::asItem);
							P2PManagerCardItem.setBinding(card,
									new GridLink(server.overworld().dimension(), PartRig.CABLE));
						}),
				new HeldCardScenario("rule_filter", FilterContent.item, RuleFilterScreen.class, null),
				new HeldCardScenario("regulator_card", CardContent.regulator, RegulatorScreen.class, test -> {
					// Applied while typing; Enter would close the screen, as in AE2.
					PartScreenScenario.fill(test, 0, "12");
					test.waitServer("N = 12", server -> {
						Integer limit = PartRig.player(server).getMainHandItem().get(CardContent.regulatorLimit.get());
						return limit != null && limit == 12;
					});
				}));
	}

	private Scenarios() {
	}
}
