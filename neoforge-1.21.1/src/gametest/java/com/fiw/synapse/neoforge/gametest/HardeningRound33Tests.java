package com.fiw.synapse.neoforge.gametest;

import static com.fiw.synapse.neoforge.gametest.StockKeeperTests.check;

import java.util.List;
import java.util.Map;

import com.fiw.synapse.bus.BusContent;
import com.fiw.synapse.bus.RuleExportBusPart;
import com.fiw.synapse.bus.RuleIOBusPart;
import com.fiw.synapse.bus.RuleImportBusPart;
import com.fiw.synapse.core.filter.Rule;
import com.fiw.synapse.core.filter.RuleFilter;
import com.fiw.synapse.core.filter.RuleKind;
import com.fiw.synapse.crafting.WatchdogContent;
import com.fiw.synapse.emitter.EmitterContent;
import com.fiw.synapse.filter.KeyRuleFilter;
import com.fiw.synapse.pylon.ChargingPylonBlockEntity;
import com.fiw.synapse.pylon.PylonContent;
import com.fiw.synapse.ring.MeRingItem;
import com.fiw.synapse.ring.RingContent;
import com.fiw.synapse.security.SecurityContent;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.minecraft.world.level.block.Blocks;

import appeng.api.config.Actionable;
import appeng.api.config.RedstoneMode;
import appeng.api.config.Settings;
import appeng.api.implementations.items.IAEItemPowerStorage;
import appeng.api.networking.GridFlags;
import appeng.api.networking.GridHelper;
import appeng.api.networking.IGridNode;
import appeng.api.parts.IPart;
import appeng.api.parts.IPartItem;
import appeng.api.stacks.AEItemKey;
import appeng.blockentity.misc.ChargerBlockEntity;
import appeng.core.definitions.AEBlocks;
import appeng.core.definitions.AEItems;

/** Hardening round 33: what DOCUMENTATION.md says about the buses, the ring, the pylon and device costs. */
final class HardeningRound33Tests {
	private static final BlockPos SIGNAL = BusNetwork.BUS.above();
	/** One operation of a Rule bus with no Speed Card. */
	private static final int ONE_OPERATION = 8;

	private HardeningRound33Tests() {
	}

	private static void card(RuleIOBusPart bus, RedstoneMode mode) {
		bus.getUpgrades().addItems(AEItems.REDSTONE_CARD.stack());
		bus.getUpgrades().addItems(BusNetwork.filterCard(true));
		bus.getConfigManager().putSetting(Settings.REDSTONE_CONTROLLED, mode);
	}

	/** "Active with signal" waits for one, moves while it is there and stops when it goes. */
	@SuppressWarnings("unchecked")
	static void redstoneCardFollowsLevel(GameTestHelper helper) {
		var bus = BusNetwork.build(helper, (IPartItem<RuleImportBusPart>) BusContent.importBus.get());
		int[] left = new int[1];
		helper.startSequence()
				.thenIdle(BusNetwork.BOOT_TICKS)
				.thenExecute(() -> {
					card(bus, RedstoneMode.HIGH_SIGNAL);
					for (int slot = 0; slot < 27; slot++) {
						BusNetwork.chest(helper).setItem(slot, new ItemStack(Items.DIRT, 64));
					}
				})
				.thenIdle(40)
				.thenExecute(() -> {
					check(helper, BusNetwork.inChest(helper, Items.DIRT) == 27 * 64, "it worked without a signal");
					helper.setBlock(SIGNAL, Blocks.REDSTONE_BLOCK);
				})
				.thenWaitUntil(() -> check(helper, BusNetwork.inChest(helper, Items.DIRT) < 27 * 64,
						"the signal did not wake the bus"))
				.thenExecute(() -> {
					helper.setBlock(SIGNAL, Blocks.AIR);
					left[0] = BusNetwork.inChest(helper, Items.DIRT);
				})
				.thenIdle(40)
				.thenExecute(() -> {
					check(helper, BusNetwork.inChest(helper, Items.DIRT) == left[0], "it went on without the signal");
					bus.getConfigManager().putSetting(Settings.REDSTONE_CONTROLLED, RedstoneMode.LOW_SIGNAL);
				})
				.thenWaitUntil(() -> check(helper, BusNetwork.inChest(helper, Items.DIRT) < left[0],
						"\"active without signal\" did not start"))
				.thenSucceed();
	}

	/** On pulse, each rising edge is exactly one operation, and a signal that stays on is no second pulse. */
	@SuppressWarnings("unchecked")
	static void redstoneCardOneMovePerPulse(GameTestHelper helper) {
		var bus = BusNetwork.build(helper, (IPartItem<RuleExportBusPart>) BusContent.exportBus.get());
		helper.startSequence()
				.thenIdle(BusNetwork.BOOT_TICKS)
				.thenExecute(() -> {
					card(bus, RedstoneMode.SIGNAL_PULSE);
					BusNetwork.insert(helper, bus, AEItemKey.of(Items.DIRT), 500);
				})
				.thenIdle(40)
				.thenExecute(() -> {
					check(helper, BusNetwork.inChest(helper, Items.DIRT) == 0, "it worked without a pulse");
					helper.setBlock(SIGNAL, Blocks.REDSTONE_BLOCK);
				})
				.thenIdle(40)
				.thenExecute(() -> {
					check(helper, BusNetwork.inChest(helper, Items.DIRT) == ONE_OPERATION,
							"the first pulse moved " + BusNetwork.inChest(helper, Items.DIRT));
					helper.setBlock(SIGNAL, Blocks.AIR);
				})
				.thenIdle(10)
				.thenExecute(() -> helper.setBlock(SIGNAL, Blocks.REDSTONE_BLOCK))
				.thenIdle(40)
				.thenExecute(() -> check(helper, BusNetwork.inChest(helper, Items.DIRT) == 2 * ONE_OPERATION,
						"two pulses moved " + BusNetwork.inChest(helper, Items.DIRT)))
				.thenSucceed();
	}

	/** AE2's Charger takes a ring and fills it to the brim, Energy Card included. */
	static void ringFillsInCharger(GameTestHelper helper) {
		RingRig rig = RingRig.build(helper);
		BlockPos at = new BlockPos(0, 1, 1);
		helper.setBlock(at, AEBlocks.CHARGER.block());
		helper.startSequence()
				.thenIdle(RingRig.BOOT_TICKS)
				.thenExecute(() -> {
					ItemStack ring = rig.ring(AEItems.ENERGY_CARD.asItem());
					((MeRingItem) ring.getItem()).extractAEPower(ring, 30_000, Actionable.MODULATE);
					var slot = ChargerBlockEntity.class.cast(helper.getBlockEntity(at)).getInternalInventory();
					check(helper, slot.addItems(ring).isEmpty(), "the Charger refused the ring");
				})
				.thenWaitUntil(() -> {
					var slot = ChargerBlockEntity.class.cast(helper.getBlockEntity(at)).getInternalInventory();
					double energy = RingRig.energy(slot.getStackInSlot(0));
					check(helper, energy == 400_000, "charged to " + energy);
				})
				.thenSucceed();
	}

	/** Portable cells and the offhand count too, no item gets more than the rate, and a stranger gets nothing. */
	static void pylonCarriedItemsRateAndTrust(GameTestHelper helper) {
		RingRig.build(helper);
		BlockPos at = new BlockPos(0, 1, 1);
		helper.setBlock(at, PylonContent.block.get());
		ServerPlayer owner = SecurityNetwork.player(helper, "PylonOwner");
		ServerPlayer stranger = SecurityNetwork.player(helper, "PylonStranger");
		SecurityNetwork.station(helper, RingRig.DRIVE.above(), owner);
		helper.startSequence().thenIdle(RingRig.BOOT_TICKS).thenExecute(() -> {
			var pylon = ChargingPylonBlockEntity.class.cast(helper.getBlockEntity(at));
			var near = helper.absolutePos(at).above().getBottomCenter();
			for (ServerPlayer player : List.of(owner, stranger)) {
				player.setPos(near);
				player.getInventory().clearContent();
				player.getInventory().setItem(3, AEItems.PORTABLE_ITEM_CELL1K.stack());
				player.getInventory().setItem(20, AEItems.COLOR_APPLICATOR.stack());
				player.getInventory().setItem(40, AEItems.WIRELESS_TERMINAL.stack());
			}
			pylon.charge(List.of(owner, stranger), 1);
			for (int slot : new int[] { 3, 20, 40 }) {
				check(helper, power(owner, slot) == 2_000, "one tick gave slot " + slot + " " + power(owner, slot));
				check(helper, power(stranger, slot) == 0, "a stranger's slot " + slot + " was charged");
			}
		}).thenSucceed();
	}

	private static double power(ServerPlayer player, int slot) {
		ItemStack stack = player.getInventory().getItem(slot);
		return ((IAEItemPowerStorage) stack.getItem()).getAECurrentPower(stack);
	}

	/** Enchanted books count as enchanted, and {@code #c:armors} excludes animal armor on 1.21.1. */
	static void rulesTakeBooksAndAnimalArmor(GameTestHelper helper) {
		var enchanted = new KeyRuleFilter(new RuleFilter(List.of(Rule.of(RuleKind.ENCHANTED, "", true)), false));
		var sharpness = helper.getLevel().registryAccess().lookupOrThrow(Registries.ENCHANTMENT)
				.getOrThrow(Enchantments.SHARPNESS);
		var levels = new ItemEnchantments.Mutable(ItemEnchantments.EMPTY);
		levels.set(sharpness, 1);
		ItemStack book = new ItemStack(Items.ENCHANTED_BOOK);
		book.set(DataComponents.STORED_ENCHANTMENTS, levels.toImmutable());
		check(helper, enchanted.allows(AEItemKey.of(book)), "an enchanted book is not enchanted");
		check(helper, !enchanted.allows(AEItemKey.of(Items.BOOK)), "a plain book is enchanted");

		var armors = new KeyRuleFilter(new RuleFilter(List.of(Rule.of(RuleKind.TAG, "#c:armors", true)), false));
		for (Item item : List.of(Items.IRON_HORSE_ARMOR, Items.WOLF_ARMOR, Items.DIAMOND_HORSE_ARMOR)) {
			check(helper, !armors.allows(AEItemKey.of(item)), "#c:armors takes " + item);
		}
		check(helper, armors.allows(AEItemKey.of(Items.NETHERITE_HELMET)), "#c:armors lost a helmet");
		check(helper, !armors.allows(AEItemKey.of(Items.IRON_SWORD)), "#c:armors takes a sword");
		helper.succeed();
	}

	/** The draw and the "needs no channel" that DOCUMENTATION.md and the guide give for each device. */
	static void deviceCostsAsDocumented(GameTestHelper helper) {
		IPart emitter = BusNetwork.build(helper, (IPartItem<?>) EmitterContent.item.get());
		IPart watchdog = appeng.api.parts.PartHelper.setPart(helper.getLevel(), helper.absolutePos(BusNetwork.BUS),
				Direction.UP, null, (IPartItem<?>) WatchdogContent.item.get());
		BlockPos pylon = new BlockPos(1, 2, 1);
		BlockPos station = new BlockPos(0, 2, 1);
		helper.setBlock(pylon, PylonContent.block.get());
		helper.setBlock(station, SecurityContent.block.get());
		helper.startSequence().thenIdle(BusNetwork.BOOT_TICKS).thenExecute(() -> Map.of(
				"Analog Level Emitter", new Cost(emitter.getGridNode(), 1),
				"Crafting Watchdog", new Cost(watchdog.getGridNode(), 1),
				"Charging Pylon", new Cost(node(helper, pylon), 2),
				"Security Station", new Cost(node(helper, station), 2)).forEach((name, cost) -> {
					check(helper, cost.node().getIdlePowerUsage() == cost.idle(),
							name + " draws " + cost.node().getIdlePowerUsage());
					check(helper, !cost.node().hasFlag(GridFlags.REQUIRE_CHANNEL), name + " needs a channel");
				})).thenSucceed();
	}

	private record Cost(IGridNode node, double idle) {
	}

	private static IGridNode node(GameTestHelper helper, BlockPos pos) {
		return GridHelper.getNodeHost(helper.getLevel(), helper.absolutePos(pos)).getGridNode(Direction.UP);
	}
}
