package com.fiw.synapse.neoforge.gametest;

import static com.fiw.synapse.neoforge.gametest.StockKeeperTests.check;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

import com.fiw.synapse.bus.BusContent;
import com.fiw.synapse.bus.RuleExportBusPart;
import com.fiw.synapse.bus.RuleImportBusPart;
import com.fiw.synapse.card.CardContent;
import com.fiw.synapse.card.RegulatorCardItem;
import com.fiw.synapse.core.filter.Rule;
import com.fiw.synapse.core.filter.RuleFilter;
import com.fiw.synapse.core.filter.RuleKind;
import com.fiw.synapse.farming.FarmingContent;
import com.fiw.synapse.filter.KeyRuleFilter;
import com.fiw.synapse.integration.NetworkMapPayload;
import com.fiw.synapse.ring.MeRingItem;
import com.fiw.synapse.ring.RingCard;
import com.fiw.synapse.ring.RingContent;
import com.fiw.synapse.ring.RingService;
import com.fiw.synapse.ring.RingStatusPayload;
import com.fiw.synapse.ring.Waypoint;
import com.fiw.synapse.stock.StockKeeperBlockEntity;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.common.ClientboundCustomPayloadPacket;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;

import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.TagsUpdatedEvent;

import appeng.api.config.Actionable;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEItemKey;
import appeng.blockentity.storage.DriveBlockEntity;
import appeng.core.definitions.AEItems;

/** Work that has nothing to do stays cheap, and remembered answers are dropped when they get old. */
final class IdleCostTests {
	private static final int TYPES = 300;

	/** A bus facing a full chest does not offer it the whole network each time, and sees room at once. */
	static void exportBusFullTarget(GameTestHelper helper) {
		RuleExportBusPart bus = BusNetwork.build(helper, BusContent.exportBus.get());
		var cells = DriveBlockEntity.class.cast(helper.getBlockEntity(new BlockPos(1, 1, 1))).getInternalInventory();
		for (int slot = 1; slot < cells.size(); slot++) {
			cells.setItemDirect(slot, AEItems.ITEM_CELL_64K.stack());
		}
		for (int slot = 0; slot < 27; slot++) {
			BusNetwork.chest(helper).setItem(slot, new ItemStack(Items.COBBLESTONE, 64));
		}
		helper.startSequence()
				.thenIdle(BusNetwork.BOOT_TICKS)
				.thenExecute(() -> {
					store(helper, bus);
					bus.getUpgrades().addItems(BusNetwork.filterCard(false, Rule.of(RuleKind.MOD, "minecraft", true)));
					long bytes = PerfMeter.bytes(() -> bus.tickingRequest(bus.getGridNode(), 5));
					check(helper, bytes < 60_000, "an operation on a full chest allocates " + bytes + " bytes");
					BusNetwork.chest(helper).setItem(0, ItemStack.EMPTY);
					bus.tickingRequest(bus.getGridNode(), 5);
					check(helper, !BusNetwork.chest(helper).getItem(0).isEmpty(), "the free slot was not seen");
				})
				.thenSucceed();
	}

	/**
	 * A bus at work sends the same item again without listing the network, still stops at N, and goes on
	 * to the next item in the same operation once the first runs out.
	 */
	static void exportBusAtWork(GameTestHelper helper) {
		RuleExportBusPart bus = BusNetwork.build(helper, BusContent.exportBus.get());
		helper.startSequence()
				.thenIdle(BusNetwork.BOOT_TICKS)
				.thenExecute(() -> {
					BusNetwork.insert(helper, bus, AEItemKey.of(Items.IRON_INGOT), 40);
					ItemStack regulator = new ItemStack(CardContent.regulator.get());
					RegulatorCardItem.setLimit(regulator, 20);
					bus.getUpgrades().addItems(regulator);
					bus.getUpgrades().addItems(BusNetwork.filterCard(false, Rule.of(RuleKind.TAG, "#c:ingots", true)));
					check(helper, perTick() == 8, "the bus has " + perTick() + " operations");
					bus.tickingRequest(bus.getGridNode(), 5);
					long scans = bus.networkScanCount();
					bus.tickingRequest(bus.getGridNode(), 5);
					check(helper, BusNetwork.inChest(helper, Items.IRON_INGOT) == 16, "not 16 iron after two operations");
					check(helper, bus.networkScanCount() == scans, "the bus listed the network to send the same again");
					BusNetwork.insert(helper, bus, AEItemKey.of(Items.GOLD_INGOT), 40);
					bus.tickingRequest(bus.getGridNode(), 5);
				})
				// The bus may go by a list that is up to ten ticks old, and a test beside this one lowers the
				// server's scan limit for a while, which makes it take turns.
				.thenWaitUntil(() -> {
					bus.tickingRequest(bus.getGridNode(), 5);
					check(helper, BusNetwork.inChest(helper, Items.GOLD_INGOT) >= 8, "gold did not follow the iron");
				})
				.thenExecute(() -> {
					check(helper, BusNetwork.inChest(helper, Items.IRON_INGOT) == 20,
							"iron went past N: " + BusNetwork.inChest(helper, Items.IRON_INGOT));
					BusNetwork.chest(helper).clearContent();
					bus.tickingRequest(bus.getGridNode(), 5);
					check(helper, BusNetwork.inChest(helper, Items.IRON_INGOT)
							+ BusNetwork.inChest(helper, Items.GOLD_INGOT) == perTick(), "an emptied chest was not filled");
				})
				.thenSucceed();
	}

	/** While only amounts change, the rules do not go over the network's kinds again. A new kind still goes out. */
	static void exportBusSameKinds(GameTestHelper helper) {
		RuleExportBusPart bus = BusNetwork.build(helper, BusContent.exportBus.get());
		long[] seen = new long[2];
		helper.startSequence()
				.thenIdle(BusNetwork.BOOT_TICKS)
				.thenExecute(() -> {
					BusNetwork.insert(helper, bus, AEItemKey.of(Items.IRON_INGOT), 4000);
					BusNetwork.insert(helper, bus, AEItemKey.of(Items.STICK), 100);
					bus.getUpgrades().addItems(BusNetwork.filterCard(false, Rule.of(RuleKind.TAG, "#c:ingots", true)));
				})
				.thenIdle(20)
				.thenExecute(() -> {
					seen[0] = bus.networkScanCount();
					seen[1] = bus.ruleScanCount();
				})
				// Emptied each time, so the bus has work and the amounts change, and it looks for more than iron.
				.thenExecuteFor(40, () -> {
					if (BusNetwork.inChest(helper, Items.IRON_INGOT) > 0) {
						BusNetwork.chest(helper).clearContent();
						BusNetwork.chest(helper).setItem(0, new ItemStack(Items.IRON_INGOT, 60));
						for (int slot = 1; slot < 27; slot++) {
							BusNetwork.chest(helper).setItem(slot, new ItemStack(Items.DIRT, 64));
						}
					}
					bus.tickingRequest(bus.getGridNode(), 5);
				})
				.thenExecute(() -> {
					check(helper, bus.networkScanCount() > seen[0] + 5, "the bus never looked at the network");
					// One more is fair: a test beside this one lowers the server's scan limit for a while.
					check(helper, bus.ruleScanCount() <= seen[1] + 1, "the rules went over the same kinds "
							+ (bus.ruleScanCount() - seen[1]) + " times");
					BusNetwork.chest(helper).clearContent();
					// The bus sends what it sent last first, so the iron has to go for the gold to get a turn.
					BusNetwork.grid(helper, bus).getStorageService().getInventory().extract(AEItemKey.of(Items.IRON_INGOT),
							10_000, Actionable.MODULATE, IActionSource.empty());
					BusNetwork.insert(helper, bus, AEItemKey.of(Items.GOLD_INGOT), 8);
				})
				.thenWaitUntil(() -> {
					bus.tickingRequest(bus.getGridNode(), 5);
					check(helper, BusNetwork.inChest(helper, Items.GOLD_INGOT) == 8, "the new kind did not go out");
				})
				.thenExecute(() -> check(helper, BusNetwork.inChest(helper, Items.STICK) == 0, "sticks went out"))
				.thenSucceed();
	}

	private static int perTick() {
		return BusContent.settings.get().operations(0);
	}

	/** A bus that may take nothing of what is there does not try to pull it from each slot. */
	static void importBusNothingAllowed(GameTestHelper helper) {
		RuleImportBusPart bus = BusNetwork.build(helper, BusContent.importBus.get());
		for (int slot = 0; slot < 27; slot++) {
			BusNetwork.chest(helper).setItem(slot, new ItemStack(Items.COBBLESTONE, 64));
		}
		bus.getUpgrades().addItems(BusNetwork.filterCard(false, Rule.of(RuleKind.ITEM, "minecraft:diamond", true)));
		helper.startSequence()
				.thenIdle(BusNetwork.BOOT_TICKS)
				.thenExecute(() -> {
					BusNetwork.grid(helper, bus);
					long bytes = PerfMeter.bytes(() -> bus.tickingRequest(bus.getGridNode(), 5));
					// 6400 in a fresh JVM, less in a warm one; 16768 when it tries each slot.
					check(helper, bytes < 10_000, "a look at a chest with nothing to take allocates " + bytes + " bytes");
					check(helper, BusNetwork.inChest(helper, Items.COBBLESTONE) == 27 * 64, "the bus took a denied item");
				})
				.thenSucceed();
	}

	private static void store(GameTestHelper helper, RuleExportBusPart bus) {
		var storage = BusNetwork.grid(helper, bus).getStorageService().getInventory();
		int types = 0;
		for (Item item : BuiltInRegistries.ITEM) {
			AEItemKey key = AEItemKey.of(new ItemStack(item));
			if (types < TYPES && key != null && item != Items.COBBLESTONE
					&& storage.insert(key, 5, Actionable.MODULATE, IActionSource.empty()) > 0) {
				types++;
			}
		}
		check(helper, types == TYPES, "only stored " + types + " types");
	}

	/** A pass over rules that are all met does not search the recipes again. */
	static void keeperPassKeepsRecipes(GameTestHelper helper) {
		StockKeeperBlockEntity keeper = StockKeeperTests.buildNetwork(helper);
		helper.startSequence()
				.thenIdle(40)
				.thenExecute(() -> {
					Item[] rules = { Items.IRON_INGOT, Items.GOLD_INGOT, Items.COPPER_INGOT, Items.REDSTONE, Items.COAL,
							Items.DIAMOND, Items.LAPIS_LAZULI, Items.EMERALD, Items.STICK };
					for (int row = 0; row < rules.length; row++) {
						keeper.setRuleItem(row, AEItemKey.of(rules[row]));
					}
					long bytes = PerfMeter.bytes(keeper::runRules);
					check(helper, bytes < 20_000, "a pass with nothing to do allocates " + bytes + " bytes");
					check(helper, keeper.form(0) != null && keeper.form(8) == null, "wrong compressed forms");
					keeper.setRuleKey(0, null);
					check(helper, keeper.form(0) == null, "a cleared row kept its compressed form");
					keeper.setRuleItem(8, AEItemKey.of(Items.WHEAT));
					check(helper, keeper.form(8) != null, "a changed row kept the old answer");
				})
				.thenSucceed();
	}

	/** Looking over a field that is not ripe leaves next to nothing behind. */
	static void planeUnripeField(GameTestHelper helper) {
		FarmingTestRig rig = new FarmingTestRig(helper, new BlockPos(1, 2, 2), Direction.EAST, true);
		for (int x = 2; x <= 4; x++) {
			for (int z = 1; z <= 3; z++) {
				rig.set(x, 1, z, Blocks.SOUL_SAND);
				rig.set(x, 2, z, Blocks.NETHER_WART);
			}
		}
		rig.install(FarmingContent.cropHarvesterModule.get(), 1);
		rig.install(FarmingContent.rangeCard.get(), 1);
		helper.startSequence()
				.thenWaitUntil(() -> rig.check(rig.plane.isActive(), "the plane is not active"))
				.thenExecute(() -> {
					long bytes = PerfMeter.bytes(() -> rig.plane.tickingRequest(rig.plane.getGridNode(), 20));
					rig.check(bytes < 2400, "a look at 9 unripe crops allocates " + bytes + " bytes");
				})
				.thenSucceed();
	}

	/** After a datapack reload a tag rule answers from the new tags. */
	static void tagRulesFollowAReload(GameTestHelper helper) {
		KeyRuleFilter filter = new KeyRuleFilter(new RuleFilter(
				List.of(Rule.of(RuleKind.TAG, "#applied_synapse:reload_test", true)), false));
		Holder.Reference<Item> holder = BuiltInRegistries.ITEM.wrapAsHolder(Items.DEBUG_STICK) instanceof
				Holder.Reference<Item> reference ? reference : null;
		check(helper, holder != null, "no registry holder");
		List<TagKey<Item>> before = holder.tags().toList();
		AEItemKey key = AEItemKey.of(Items.DEBUG_STICK);
		check(helper, !filter.allows(key), "allowed before the tag exists");
		List<TagKey<Item>> after = new ArrayList<>(before);
		after.add(TagKey.create(BuiltInRegistries.ITEM.key(),
				ResourceLocation.fromNamespaceAndPath("applied_synapse", "reload_test")));
		bindTags(holder, after);
		try {
			postReload(helper);
			check(helper, filter.allows(key), "still answers from the tags before the reload");
		} finally {
			bindTags(holder, before);
			postReload(helper);
		}
		helper.succeed();
	}

	/** Tags changed, but without the server data other listeners would read from a full reload. */
	private static void postReload(GameTestHelper helper) {
		NeoForge.EVENT_BUS.post(new TagsUpdatedEvent(
				helper.getLevel().getServer().registryAccess(), true, true));
	}

	/** What the game does with a holder when it loads tags. The method is not public. */
	private static void bindTags(Holder.Reference<Item> holder, Collection<TagKey<Item>> tags) {
		try {
			var bind = Holder.Reference.class.getDeclaredMethod("bindTags", Collection.class);
			bind.setAccessible(true);
			bind.invoke(holder, tags);
		} catch (ReflectiveOperationException e) {
			throw new IllegalStateException(e);
		}
	}

	/** A ring whose state did not change sends nothing; a new waypoint and taking it off are sent. */
	static void ringSendsOnlyChanges(GameTestHelper helper) {
		RingRig rig = RingRig.build(helper);
		helper.startSequence().thenIdle(RingRig.BOOT_TICKS).thenExecute(() -> {
			ServerPlayer player = SecurityNetwork.player(helper, "RingPackets");
			BlockPos at = helper.absolutePos(new BlockPos(3, 1, 3));
			player.setPos(at.getX() + 0.5, at.getY(), at.getZ() + 0.5);
			var usual = player.connection;
			List<CustomPacketPayload> sent = listen(helper, player);
			ItemStack ring = rig.ring(RingRig.card(RingCard.HUD), RingContent.creativeEnergyCard.get());
			RingContent.slot.set(player, ring);

			RingService.update(player);
			check(helper, count(sent, RingStatusPayload.class) == 1 && count(sent, NetworkMapPayload.class) == 1,
					"putting the ring on sent " + sent);
			RingService.update(player);
			sent.clear();
			RingService.update(player);
			check(helper, sent.isEmpty(), "nothing changed, but sent " + sent);

			MeRingItem.setWaypoints(RingRig.worn(player),
					List.of(new Waypoint("home", GlobalPos.of(helper.getLevel().dimension(), at))));
			RingService.update(player);
			check(helper, count(sent, RingStatusPayload.class) == 1, "the new waypoint was not sent");
			sent.clear();
			RingContent.slot.set(player, ItemStack.EMPTY);
			RingService.update(player);
			check(helper, sent.contains(RingStatusPayload.REMOVED), "taking the ring off was not sent");
			RingService.forget(player);
			player.connection = usual;
		}).thenSucceed();
	}

	private static long count(List<CustomPacketPayload> sent, Class<?> type) {
		return sent.stream().filter(type::isInstance).count();
	}

	private static List<CustomPacketPayload> listen(GameTestHelper helper, ServerPlayer player) {
		List<CustomPacketPayload> sent = new ArrayList<>();
		Connection connection = TestConnections.open();
		player.connection = new ServerGamePacketListenerImpl(helper.getLevel().getServer(), connection, player,
				CommonListenerCookie.createInitial(player.getGameProfile(), false)) {
			@Override
			public void send(Packet<?> packet) {
				if (packet instanceof ClientboundCustomPayloadPacket custom) {
					sent.add(custom.payload());
				}
			}
		};
		return sent;
	}

	private IdleCostTests() {
	}
}
