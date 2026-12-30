package com.fiw.synapse.neoforge.gametest;

import static com.fiw.synapse.neoforge.gametest.StockKeeperTests.check;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Supplier;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.core.LogEvent;
import org.apache.logging.log4j.core.Logger;
import org.apache.logging.log4j.core.appender.AbstractAppender;
import org.apache.logging.log4j.core.config.Property;

import com.fiw.synapse.AppliedSynapse;
import com.fiw.synapse.bus.BusContent;
import com.fiw.synapse.core.ring.FeedMode;
import com.fiw.synapse.core.security.LogEntry;
import com.fiw.synapse.crafting.queue.CraftingQueueContent;
import com.fiw.synapse.farming.CropOverride;
import com.fiw.synapse.farming.FarmingContent;
import com.fiw.synapse.pylon.ChargingPylonBlockEntity;
import com.fiw.synapse.pylon.PylonContent;
import com.fiw.synapse.ring.MeRingItem;
import com.fiw.synapse.ring.RingCard;
import com.fiw.synapse.ring.RingContent;
import com.fiw.synapse.ring.RingService;
import com.fiw.synapse.ring.feed.FeedSettings;
import com.fiw.synapse.scanner.ScannerContent;
import com.fiw.synapse.security.SecurityContent;
import com.fiw.synapse.security.SecurityStationBlockEntity;
import com.fiw.synapse.stock.StockContent;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;

import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.registries.datamaps.DataMapsUpdatedEvent;

import appeng.api.config.Actionable;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.AEKey;
import appeng.core.definitions.AEParts;

/** Hardening round 49: the settings the documentation promises, changed in the server's own config. */
final class HardeningRound49Tests {
	/** What each line of applied_synapse-server.toml is for. */
	private static Map<String, Supplier<Object>> settings() {
		Map<String, Supplier<Object>> all = new LinkedHashMap<>();
		all.put("stock_keeper.interval_ticks", () -> StockContent.settings.get().intervalTicks());
		all.put("stock_keeper.margin", () -> StockContent.settings.get().margin());
		all.put("stock_keeper.energy_per_item", () -> StockContent.settings.get().energyPerItem());
		all.put("stock_keeper.ticks_per_craft", () -> StockContent.settings.get().craftTicks());
		all.put("rule_buses.operations_multiplier", () -> BusContent.settings.get().operationsMultiplier());
		all.put("rule_buses.export_scan_limit", () -> BusContent.settings.get().scanLimit());
		all.put("rule_buses.energy_per_item", () -> BusContent.settings.get().energyPerItem());
		all.put("rule_buses.regulator_default", () -> BusContent.settings.get().regulatorDefault());
		all.put("harvesting_plane.ticks_per_block", () -> FarmingContent.settings.get().ticksPerOperation());
		all.put("harvesting_plane.energy_per_block", () -> FarmingContent.settings.get().energyPerBlock());
		all.put("harvesting_plane.radius_per_range_card", () -> FarmingContent.settings.get().radiusPerRangeCard());
		all.put("harvesting_plane.max_tree_logs", () -> FarmingContent.settings.get().maxTreeLogs());
		all.put("harvesting_plane.min_tree_leaves", () -> FarmingContent.settings.get().minTreeLeaves());
		all.put("harvesting_plane.break_leaves", () -> FarmingContent.settings.get().breakLeaves());
		all.put("harvesting_plane.drop_radius", () -> FarmingContent.settings.get().dropRadius());
		all.put("security.station_log_lines", () -> SecurityContent.settings.get().stationLog());
		all.put("security.terminal_log_lines", () -> SecurityContent.settings.get().terminalLog());
		all.put("security.merge_seconds", () -> SecurityContent.settings.get().mergeSeconds());
		all.put("security.log_file", () -> SecurityContent.settings.get().logFile());
		all.put("security.intrusion_alert_range", () -> SecurityContent.settings.get().intrusionRange());
		all.put("crafting_queue.max_queue_size", () -> CraftingQueueContent.settings.get().maxQueueSize());
		all.put("crafting_queue.check_interval_ticks", () -> CraftingQueueContent.settings.get().checkIntervalTicks());
		all.put("crafting_queue.dispatch_energy_cost", () -> CraftingQueueContent.settings.get().dispatchEnergyCost());
		all.put("network_scanner.scan_interval_ticks", () -> ScannerContent.settings.get().scanTicks());
		all.put("network_scanner.outline_range", () -> ScannerContent.settings.get().range());
		all.put("network_scanner.max_outlines", () -> ScannerContent.settings.get().maxOutlines());
		all.put("network_scanner.stuck_seconds", () -> ScannerContent.settings.get().stuckSeconds());
		all.put("network_scanner.energy_per_scan", () -> ScannerContent.settings.get().energyPerScan());
		all.put("network_scanner.energy_capacity", () -> ScannerContent.settings.get().capacity());
		all.put("network_scanner.memory_limit", () -> ScannerContent.settings.get().memoryLimit());
		all.put("network_scanner.owner_only", () -> ScannerContent.settings.get().ownerOnly());
		all.put("ring.battery", () -> RingContent.settings.get().battery());
		all.put("ring.dense_energy_card_multiplier", () -> RingContent.settings.get().densePerCard());
		all.put("ring.singularity_energy_card_multiplier",
				() -> RingContent.settings.get().singularityPerCard());
		all.put("ring.idle_energy_per_card", () -> RingContent.settings.get().idlePerCard());
		all.put("ring.energy_per_item", () -> RingContent.settings.get().energyPerItem());
		all.put("ring.totem_energy", () -> RingContent.settings.get().totemEnergy());
		all.put("ring.totem_cooldown", () -> RingContent.settings.get().totemCooldown());
		all.put("ring.auto_feed_below", () -> RingContent.settings.get().feedBelow());
		all.put("ring.rockets_kept", () -> RingContent.settings.get().rocketsKept());
		all.put("ring.recharge_per_tick", () -> RingContent.settings.get().rechargePerTick());
		all.put("ring.signal_card_energy", () -> RingContent.settings.get().signalPerTick());
		all.put("ring.team_mark_lifetime", () -> RingContent.settings.get().markLifetime());
		all.put("charging_pylon.range", () -> PylonContent.settings.get().range());
		all.put("charging_pylon.charge_per_tick", () -> PylonContent.settings.get().chargePerTick());
		all.put("charging_pylon.idle_power", () -> PylonContent.settings.get().idlePower());
		return all;
	}

	/** Each value of the config file is the setting of its name, and no other. */
	static void everyConfigValueReachesItsSetting(GameTestHelper helper) {
		Map<String, Supplier<Object>> settings = settings();
		var values = ConfigFile.values();
		check(helper, values.keySet().equals(settings.keySet()),
				"the file has " + values.keySet() + ", expected " + settings.keySet());
		values.forEach((name, value) -> {
			Object changed = switch (value.get()) {
				case Boolean flag -> !flag;
				case Integer number -> number + 1;
				case Double number -> number + 1;
				default -> throw new IllegalStateException(name + " is " + value.get());
			};
			Map<String, Object> expected = read(settings);
			expected.put(name, changed);
			ConfigFile.with(Map.of(name, changed), () -> {
				Map<String, Object> now = read(settings);
				now.entrySet().removeIf(entry -> entry.getValue().equals(expected.get(entry.getKey())));
				check(helper, now.isEmpty(), name + " set to " + changed + " gives " + now);
			});
		});
		helper.succeed();
	}

	private static Map<String, Object> read(Map<String, Supplier<Object>> settings) {
		Map<String, Object> now = new LinkedHashMap<>();
		settings.forEach((name, setting) -> now.put(name, setting.get()));
		return now;
	}

	/** Hunger limit of the mode Auto eat, rockets kept and the price of an item. */
	static void ringFollowsItsSettings(GameTestHelper helper) {
		RingRig rig = RingRig.build(helper);
		helper.startSequence().thenIdle(RingRig.BOOT_TICKS).thenExecute(() -> {
			rig.insert(Items.BREAD, 10);
			rig.insert(Items.FIREWORK_ROCKET, 64);
		}).thenIdle(3).thenExecute(() -> {
			Player player = rig.wearer(rig.ring(RingRig.card(RingCard.AUTO_FEED), RingRig.card(RingCard.ROCKET_SUPPLY)));
			FoodCardTests.set(player, FeedSettings.DEFAULT.withMode(FeedMode.AUTO));
			player.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.ELYTRA));
			player.startFallFlying();
			player.getFoodData().setFoodLevel(10);
			double before = RingRig.energy(RingRig.worn(player));
			ConfigFile.with(Map.of("ring.auto_feed_below", 9, "ring.rockets_kept", 5, "ring.energy_per_item", 100.0,
					"ring.idle_energy_per_card", 0.0), () -> RingService.update(player));
			double used = before - RingRig.energy(RingRig.worn(player));
			check(helper, player.getFoodData().getFoodLevel() == 10, "ate above the hunger limit");
			check(helper, player.getOffhandItem().getCount() == 5, "keeps " + player.getOffhandItem());
			check(helper, used == 500, "five rockets at 100 AE cost " + used);
			ConfigFile.with(Map.of("ring.auto_feed_below", 10), () -> RingService.update(player));
			check(helper, player.getFoodData().getFoodLevel() == 15, "did not eat at the hunger limit");
			RingService.forget(player);
		}).thenSucceed();
	}

	/** Range, charge rate and own draw, for a pylon that already stands there. */
	static void pylonFollowsItsSettings(GameTestHelper helper) {
		RingRig rig = RingRig.build(helper);
		BlockPos at = new BlockPos(2, 2, 1);
		helper.setBlock(at, PylonContent.block.get());
		var pylon = ChargingPylonBlockEntity.class.cast(helper.getBlockEntity(at));
		helper.startSequence().thenIdle(RingRig.BOOT_TICKS).thenExecute(() -> {
			ItemStack ring = rig.ring();
			((MeRingItem) ring.getItem()).extractAEPower(ring, 100_000, Actionable.MODULATE);
			Player player = rig.wearer(ring);
			BlockPos far = helper.absolutePos(at).east(10);
			player.setPos(far.getX() + 0.5, far.getY(), far.getZ() + 0.5);
			check(helper, pylon.charge(List.of(player), 10) == 0, "charged from ten blocks away");
			ConfigFile.with(Map.of("charging_pylon.range", 12, "charging_pylon.charge_per_tick", 30.0), () -> {
				double moved = pylon.charge(List.of(player), 10);
				check(helper, moved == 300, "ten ticks at 30 AE moved " + moved);
			});
			ConfigFile.with(Map.of("charging_pylon.idle_power", 7.0),
					() -> pylon.tickingRequest(pylon.node().getNode(), 10));
			double draw = pylon.node().getNode().getIdlePowerUsage();
			check(helper, draw == 7, "draws " + draw + " AE/t");
		}).thenSucceed();
	}

	/** The station keeps as many lines, and joins what is as close, as the config says now. */
	static void logFollowsItsSettings(GameTestHelper helper) {
		SecurityNetwork.build(helper, AEParts.TERMINAL.get());
		SecurityStationBlockEntity station = SecurityNetwork.station(helper, SecurityNetwork.STATION,
				SecurityNetwork.player(helper, "OwnerSettings"));
		UUID player = UUID.randomUUID();
		LogEntry<AEKey> take = LogEntry.move(1_000, player, "Someone", LogEntry.Action.TAKE,
				AEItemKey.of(Items.STONE), 1);
		station.record(take);
		station.record(take);
		check(helper, station.log().lines().size() == 1, "at once, but not one line: " + station.log().lines());
		LogEntry<AEKey> later = LogEntry.move(8_000, player, "Someone", LogEntry.Action.TAKE,
				AEItemKey.of(Items.STONE), 1);
		ConfigFile.with(Map.of("security.merge_seconds", 10), () -> station.record(later));
		check(helper, station.log().lines().size() == 1, "7 seconds apart with 10 allowed: " + station.log().lines());
		ConfigFile.with(Map.of("security.station_log_lines", 2), () -> {
			for (var item : List.of(Items.DIRT, Items.SAND, Items.GRAVEL)) {
				station.record(LogEntry.move(9_000, player, "Someone", LogEntry.Action.TAKE, AEItemKey.of(item), 1));
			}
		});
		var kept = station.log().lines().stream().map(LogEntry::key).toList();
		check(helper, kept.equals(List.of(AEItemKey.of(Items.GRAVEL), AEItemKey.of(Items.SAND))), "kept " + kept);
		helper.succeed();
	}

	/** An override that can never call its block ripe is one the pack maker gets told about. */
	static void uselessCropOverrideIsNamed(GameTestHelper helper) {
		check(helper, new CropOverride("age", 7, false).canMature(Blocks.WHEAT), "age 7 of wheat");
		check(helper, new CropOverride("berries", 1, true).canMature(Blocks.CAVE_VINES), "a true or false property");
		check(helper, !new CropOverride("aeg", 7, false).canMature(Blocks.WHEAT), "a property wheat does not have");
		check(helper, !new CropOverride("age", 8, false).canMature(Blocks.WHEAT), "an age wheat never reaches");
		check(helper, !new CropOverride("facing", 1, false).canMature(Blocks.FURNACE), "a property without numbers");

		// The test data has one of each: snow that is ripe at 8 layers, and a dead bush with a made up property.
		List<String> warnings = new ArrayList<>();
		var logger = (Logger) LogManager.getLogger(AppliedSynapse.LOGGER.getName());
		var appender = new AbstractAppender("harden49", null, null, true, Property.EMPTY_ARRAY) {
			@Override
			public void append(LogEvent event) {
				warnings.add(event.getMessage().getFormattedMessage());
			}
		};
		appender.start();
		logger.addAppender(appender);
		try {
			NeoForge.EVENT_BUS.post(new DataMapsUpdatedEvent(helper.getLevel().registryAccess(), BuiltInRegistries.BLOCK,
					DataMapsUpdatedEvent.UpdateCause.SERVER_RELOAD));
		} finally {
			logger.removeAppender(appender);
		}
		check(helper, warnings.stream().filter(line -> line.contains("Crop override")).count() == 1
				&& warnings.stream().anyMatch(line -> line.contains("minecraft:dead_bush") && line.contains("ripeness")),
				"the log says " + warnings);
		helper.succeed();
	}

	private HardeningRound49Tests() {
	}
}
