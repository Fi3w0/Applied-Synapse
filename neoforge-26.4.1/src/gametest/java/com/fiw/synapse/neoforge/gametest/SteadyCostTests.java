package com.fiw.synapse.neoforge.gametest;

import static com.fiw.synapse.neoforge.gametest.StockKeeperTests.check;

import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import com.fiw.synapse.bus.BusContent;
import com.fiw.synapse.bus.RuleStorageBusPart;
import com.fiw.synapse.community.CommunityContent;
import com.fiw.synapse.community.CommunityLogMenu;
import com.fiw.synapse.community.CommunityTerminalPart;
import com.fiw.synapse.core.filter.Rule;
import com.fiw.synapse.core.filter.RuleKind;
import com.fiw.synapse.core.scanner.ScannerSettings;
import com.fiw.synapse.core.security.LogEntry;
import com.fiw.synapse.grid.GridLink;
import com.fiw.synapse.ring.MeRingItem;
import com.fiw.synapse.ring.RingCard;
import com.fiw.synapse.ring.RingContent;
import com.fiw.synapse.ring.RingService;
import com.fiw.synapse.scanner.ProblemCollector;
import com.fiw.synapse.security.StationMenu;
import com.fiw.synapse.security.StationPayloads;
import com.fiw.synapse.stock.StockContent;
import com.fiw.synapse.stock.StockKeeperBlockEntity;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;

import appeng.api.config.Actionable;
import appeng.api.networking.GridHelper;
import appeng.api.networking.security.IActionSource;
import appeng.api.parts.IPartItem;
import appeng.api.parts.PartHelper;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.AEKey;
import appeng.api.stacks.KeyCounter;
import appeng.api.storage.MEStorage;
import appeng.api.util.AEColor;
import appeng.core.definitions.AEParts;

/** What an open screen or a worn ring costs while others keep the network busy. */
final class SteadyCostTests {
	private static final int TICKS = 40;
	private static final int KINDS = 1400;

	/** One of each of many items, as a large network lists them. */
	private record ManyKinds() implements MEStorage {
		@Override
		public void getAvailableStacks(KeyCounter out) {
			for (int i = 1; i <= KINDS; i++) {
				out.add(AEItemKey.of(BuiltInRegistries.ITEM.byId(i)), 1);
			}
			if (BuiltInRegistries.ITEM.getId(Items.TOTEM_OF_UNDYING) > KINDS) {
				out.add(AEItemKey.of(Items.TOTEM_OF_UNDYING), 1);
			}
		}

		@Override
		public Component getDescription() {
			return Component.empty();
		}
	}

	/** Wearers of one network share what was counted, not only the list it was counted from. */
	static void ringWearersShareOneCount(GameTestHelper helper) {
		RingRig rig = RingRig.build(helper);
		Player[] wearer = new Player[1];
		long[] small = new long[1];
		helper.startSequence()
				.thenIdle(RingRig.BOOT_TICKS)
				.thenExecute(() -> {
					rig.insert(Items.ARROW, 5);
					wearer[0] = rig.wearer(rig.ring(RingRig.card(RingCard.HUD), RingContent.creativeEnergyCard.get()));
					small[0] = PerfMeter.bytes(() -> RingService.update(wearer[0]));
					rig.grid().getStorageService().addGlobalStorageProvider(mounts -> mounts.mount(new ManyKinds()));
				})
				.thenIdle(2)
				.thenExecute(() -> {
					check(helper, RingService.refresh(wearer[0]).network().totems() == 1, "the ring does not see the new items");
					long large = PerfMeter.bytes(() -> RingService.update(wearer[0]));
					check(helper, large < small[0] + 5_000, "an update allocates " + large + " bytes with " + KINDS
							+ " kinds stored, " + small[0] + " with one");
					RingService.forget(wearer[0]);
				})
				.thenSucceed();
	}

	/** An update asks for each card many times. */
	static void ringReadsItsCardsWithoutGarbage(GameTestHelper helper) {
		ItemStack ring = new ItemStack(RingContent.ring.get());
		for (RingCard card : List.of(RingCard.HUD, RingCard.TOTEM_BACKUP, RingCard.QUICK_DEPOSIT)) {
			MeRingItem.cards(ring).addItems(new ItemStack(RingContent.card(card)));
		}
		long bytes = PerfMeter.bytes(() -> {
			for (RingCard card : RingCard.values()) {
				for (int i = 0; i < 100; i++) {
					MeRingItem.installed(ring, card);
				}
			}
		}) / (100 * RingCard.values().length);
		check(helper, bytes < 24, "a look for a card allocates " + bytes + " bytes");
		check(helper, MeRingItem.installed(ring.copy(), RingCard.HUD) && !MeRingItem.installed(ring, RingCard.RECHARGE),
				"the ring reads the wrong cards");
		var cards = MeRingItem.cards(ring);
		cards.setItemDirect(0, new ItemStack(RingContent.card(RingCard.RECHARGE)));
		check(helper, MeRingItem.installed(ring, RingCard.RECHARGE) && !MeRingItem.installed(ring, RingCard.TOTEM_BACKUP),
				"the ring does not see a swapped card");
		cards.setItemDirect(0, ItemStack.EMPTY);
		check(helper, !MeRingItem.installed(ring, RingCard.RECHARGE) && MeRingItem.activeCount(ring) == 2,
				"the ring does not see a card taken out");
		helper.succeed();
	}

	/** A ring with the HUD card has its network looked over once a second, cables and all. */
	static void unchangedNetworkIsScannedWithoutGarbage(GameTestHelper helper) {
		int side = 12;
		var level = helper.getLevel();
		for (int x = 0; x < side; x++) {
			for (int z = 0; z < side; z++) {
				PartHelper.setPart(level, helper.absolutePos(new BlockPos(x, 1, z)), null, null,
						AEParts.GLASS_CABLE.item(AEColor.TRANSPARENT));
			}
		}
		BlockPos corner = helper.absolutePos(new BlockPos(0, 1, 0));
		var link = new GridLink(level.dimension(), corner);
		List<Long> seen = new ArrayList<>();
		helper.startSequence()
				.thenIdle(20)
				.thenExecuteFor(TICKS, () -> {
					var grid = GridHelper.getNodeHost(level, corner).getGridNode(null).getGrid();
					check(helper, grid.size() == side * side, "the cables are not one network");
					seen.add(PerfMeter.once(() -> ProblemCollector.scan(level.getServer(), link, grid,
							ScannerSettings.DEFAULTS)));
				})
				.thenExecute(() -> {
					var last = seen.subList(TICKS / 2, TICKS).stream().sorted().toList();
					long each = last.get(last.size() / 2) / (side * side);
					check(helper, each < 40, "a scan allocates " + each + " bytes for each cable");
				})
				.thenSucceed();
	}

	/** AE2 asks for the list each tick while a level emitter is on the network. The answer has to stay right. */
	static void storageBusKeepsItsList(GameTestHelper helper) {
		RuleStorageBusPart bus = BusNetwork.build(helper, BusContent.storageBus.get());
		var gold = AEItemKey.of(Items.GOLD_INGOT);
		var stick = AEItemKey.of(Items.STICK);
		long[] built = new long[1];
		helper.startSequence()
				.thenIdle(BusNetwork.BOOT_TICKS)
				.thenExecute(() -> {
					BusNetwork.chest(helper).setItem(0, new ItemStack(Items.GOLD_INGOT, 3));
					BusNetwork.chest(helper).setItem(1, new ItemStack(Items.STICK, 7));
					bus.getUpgrades().addItems(BusNetwork.filterCard(false, Rule.of(RuleKind.TAG, "#c:ingots", true)));
				})
				.thenWaitUntil(() -> check(helper, BusNetwork.stored(helper, bus, gold) == 3, "the gold is not listed"))
				.thenIdle(5)
				.thenExecute(() -> built[0] = bus.listsBuilt())
				.thenExecuteFor(TICKS, () -> check(helper, BusNetwork.stored(helper, bus, gold) == 3
						&& BusNetwork.stored(helper, bus, stick) == 0, "the kept list is wrong"))
				.thenExecute(() -> {
					long more = bus.listsBuilt() - built[0];
					check(helper, more <= 2, "the rules went over an unchanged chest " + more + " times");
					BusNetwork.grid(helper, bus).getStorageService().getInventory().extract(gold, 1, Actionable.MODULATE,
							IActionSource.empty());
					check(helper, BusNetwork.stored(helper, bus, gold) == 2, "a take is not in the list at once");
					check(helper, BusNetwork.stored(helper, bus, gold) == 2, "a take is not in the kept list");
					BusNetwork.chest(helper).setItem(2, new ItemStack(Items.GOLD_INGOT, 10));
				})
				.thenWaitUntil(() -> check(helper, BusNetwork.stored(helper, bus, gold) == 12,
						"what others put in is not listed"))
				.thenExecute(() -> {
					bus.getUpgrades().setItemDirect(0, BusNetwork.filterCard(false, Rule.of(RuleKind.ITEM, "minecraft:stick", true)));
					check(helper, BusNetwork.stored(helper, bus, gold) == 0 && BusNetwork.stored(helper, bus, stick) == 7,
							"the list goes by the old rules");
					helper.setBlock(BusNetwork.CHEST, Blocks.AIR);
				})
				.thenWaitUntil(() -> check(helper, BusNetwork.stored(helper, bus, stick) == 0, "a removed chest is still listed"))
				.thenSucceed();
	}

	/** Items move all the time on a working base. The whole log need not go out for each of them. */
	static void stationScreenWaitsWithTheLog(GameTestHelper helper) {
		var owner = new ArrayList<StationPayloads.View>();
		var player = TestConnections.join(helper, "LogReader", payload -> {
			if (payload instanceof StationPayloads.View view) {
				owner.add(view);
			}
		});
		var station = SecurityNetwork.station(helper, new BlockPos(1, 1, 1), player);
		for (int i = 0; i < StationMenu.LOG_LINES; i++) {
			station.record(line(i));
		}
		var menu = (StationMenu) station.createMenu(1, player.getInventory(), player);
		int[] tick = { StationMenu.LOG_LINES };
		helper.startSequence()
				.thenIdle(5)
				.thenExecute(() -> {
					menu.broadcastChanges();
					check(helper, owner.size() == 1, "an opened screen got " + owner.size() + " answers");
				})
				.thenExecuteFor(TICKS, () -> {
					station.record(line(tick[0]++));
					menu.broadcastChanges();
				})
				.thenExecute(() -> {
					check(helper, owner.size() > 2 && owner.size() <= 6,
							"the log went out " + owner.size() + " times in " + TICKS + " ticks");
					int lines = owner.stream().skip(1).mapToInt(sent -> sent.view().log().size()).sum();
					check(helper, lines <= TICKS, TICKS + " new lines went out as " + lines);
					int before = owner.size();
					station.addTrusted(UUID.randomUUID(), "NewFriend");
					menu.broadcastChanges();
					check(helper, owner.size() == before + 1, "a trusted player did not show at once");
				})
				.thenExecuteFor(TICKS, menu::broadcastChanges)
				.thenExecute(() -> {
					var client = new StationMenu(1, player.getInventory());
					player.containerMenu = client;
					owner.forEach(sent -> sent.apply(player));
					player.containerMenu = player.inventoryMenu;
					check(helper, client.view().log().equals(station.log().newest(StationMenu.LOG_LINES)),
							"the screen does not show the newest lines");
					helper.getLevel().getServer().getPlayerList().remove(player);
				})
				.thenSucceed();
	}

	@SuppressWarnings("unchecked")
	static void communityLogWaitsToo(GameTestHelper helper) {
		CommunityTerminalPart terminal = SecurityNetwork.build(helper,
				(IPartItem<CommunityTerminalPart>) CommunityContent.item.get());
		var viewer = SecurityNetwork.player(helper, "LogViewer");
		var menu = new CommunityLogMenu(CommunityContent.logMenu.get(), 1, viewer.getInventory(), terminal);
		terminal.record(line(0));
		menu.broadcastChanges();
		check(helper, menu.view.lines().size() == 1, "an opened log is empty");
		Set<Object> views = Collections.newSetFromMap(new IdentityHashMap<>());
		for (int i = 1; i <= TICKS; i++) {
			terminal.record(line(i));
			menu.broadcastChanges();
			views.add(menu.view);
		}
		check(helper, views.size() > 2 && views.size() <= 5, "the log was built " + views.size() + " times in " + TICKS
				+ " ticks");
		for (int i = 0; i < TICKS; i++) {
			menu.broadcastChanges();
		}
		check(helper, menu.view.lines().equals(terminal.logLines()), "the last lines are missing");
		helper.succeed();
	}

	private static LogEntry<AEKey> line(int at) {
		return LogEntry.move(at * 60_000L, new UUID(0, at % 7), "Visitor" + at % 7, LogEntry.Action.TAKE,
				AEItemKey.of(Items.IRON_INGOT), 1 + at);
	}

	/** Its pictures change when a rule does, not each tick. */
	static void stockScreenKeepsItsPictures(GameTestHelper helper) {
		BlockPos pos = new BlockPos(1, 1, 1);
		helper.setBlock(pos, StockContent.block.get());
		var keeper = helper.getBlockEntity(pos, StockKeeperBlockEntity.class);
		var viewer = SecurityNetwork.player(helper, "StockViewer");
		var items = List.of(Items.IRON_INGOT, Items.GOLD_INGOT, Items.COPPER_INGOT, Items.DIAMOND, Items.EMERALD,
				Items.COAL, Items.REDSTONE, Items.LAPIS_LAZULI, Items.RAW_IRON);
		for (int row = 0; row < items.size(); row++) {
			keeper.setRuleKey(row, AEItemKey.of(items.get(row)));
		}
		var menu = keeper.createMenu(1, viewer.getInventory(), viewer);
		menu.broadcastChanges();
		var before = menu.getSlot(0).getItem();
		menu.broadcastChanges();
		check(helper, menu.getSlot(0).getItem() == before, "an unchanged rule got a new picture");
		keeper.setRuleKey(0, AEItemKey.of(Items.QUARTZ));
		keeper.setRuleKey(1, null);
		menu.broadcastChanges();
		check(helper, menu.getSlot(0).getItem().is(Items.QUARTZ) && menu.getSlot(1).getItem().isEmpty()
				&& menu.getSlot(2).getItem().is(Items.COPPER_INGOT), "a changed rule kept its old picture");
		helper.succeed();
	}

	private SteadyCostTests() {
	}
}
