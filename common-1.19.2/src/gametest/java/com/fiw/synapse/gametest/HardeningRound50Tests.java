package com.fiw.synapse.gametest;

import static com.fiw.synapse.gametest.StockKeeperTests.check;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

import com.fiw.synapse.bus.RuleIOBusPart;
import com.fiw.synapse.bus.RuleStorageBusPart;
import com.fiw.synapse.core.RuleOptions;
import com.fiw.synapse.core.filter.Rule;
import com.fiw.synapse.core.filter.RuleKind;
import com.fiw.synapse.gametest.ChaosSite.Bus;
import com.fiw.synapse.security.SecurityContent;
import com.fiw.synapse.security.SecurityStationBlockEntity;
import com.fiw.synapse.stock.StockContent;
import com.fiw.synapse.stock.StockKeeperBlockEntity;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.Container;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

import appeng.api.config.Actionable;
import appeng.api.networking.IGrid;
import appeng.api.networking.security.IActionSource;
import appeng.api.parts.PartHelper;
import appeng.api.stacks.AEItemKey;
import appeng.api.storage.StorageCells;
import appeng.api.upgrades.IUpgradeableObject;
import appeng.blockentity.networking.EnergyCellBlockEntity;
import appeng.blockentity.storage.DriveBlockEntity;
import appeng.core.definitions.AEBlocks;
import appeng.core.definitions.AEItems;
import appeng.util.Platform;

/**
 * Hardening round 50: a Stock Keeper and five Rule buses at work while their network loses power, channels,
 * drives, buses and chunks in a random but repeatable order. After every tick each item is still there, once.
 */
final class HardeningRound50Tests {
	private static final int TICKS = 1500;

	/** What happens to the network: up to HOLD_BACK everyday use, then what goes wrong. */
	private enum Event {
		RULES, CARDS, STOCK, TAKE, HOLD_BACK,
		PAUSE, POWER, LOW_POWER, CHANNELS, BREAK_BUS, BREAK_CABLE, BREAK_KEEPER, BREAK_DRIVE, BREAK_CHEST, CELL_OUT,
		RELOAD_CABLE, RELOAD_KEEPER, RELOAD_DRIVE, UNLOAD_FAR, UNLOAD_HOME, UNLOAD_ALL, STATION
	}

	private static final class Run {
		private final GameTestHelper helper;
		private final ChaosSite site;
		private final Random random;
		private final Deque<String> trace = new ArrayDeque<>();
		private final Map<Event, Integer> happened = new EnumMap<>(Event.class);
		private final Player owner;
		private Map<String, Long> expected;
		private int wait;
		private int crafts;
		private int moves;
		private boolean wasCrafting;
		/** A chunk is on its way out; it is asked back when it is gone. */
		private boolean unloading;
		/** How much longer it stays away. */
		private int away;

		Run(GameTestHelper helper, int seed) {
			this.helper = helper;
			site = new ChaosSite(helper.getLevel(), seed);
			random = new Random(seed);
			owner = TestCompat.player(helper, GameType.SURVIVAL);
		}

		private boolean chance(int in) {
			return random.nextInt(in) == 0;
		}

		void tick() {
			if (unloading) {
				// The half that is still there goes on being used meanwhile.
				if (site.isHomeLoaded() && chance(4)) {
					run(chance(4) ? Event.RULES : Event.TAKE);
				}
				if (!site.isGone() || away-- > 0) {
					return;
				}
				note("back");
				site.loadHome(true);
				site.loadFar(true);
				unloading = false;
			}
			if (!site.isComplete()) {
				return;
			}
			site.connectFarDrive(true);
			site.holdDrops();
			Map<String, Long> found = site.count();
			check(helper, found.equals(expected), "expected " + expected + ", found " + found + " after " + trace);
			watch();
			if (wait-- > 0) {
				return;
			}
			wait = random.nextInt(12);
			if (chance(2)) {
				repair();
			}
			Event event = Event.values()[random.nextInt(chance(3) ? Event.values().length : Event.POWER.ordinal())];
			note(event.name());
			happened.merge(event, 1, Integer::sum);
			run(event);
			found = site.count();
			check(helper, found.equals(expected), "expected " + expected + ", at once " + found + " after " + trace);
		}

		private void note(String what) {
			trace.add(helper.getTick() + " " + what);
			if (trace.size() > 12) {
				trace.remove();
			}
		}

		/** Counts what the parts got done, so a run in which nothing worked cannot pass. */
		private void watch() {
			boolean crafting = site.keeper() != null && site.keeper().crafterBusy();
			if (crafting && !wasCrafting) {
				crafts++;
			}
			wasCrafting = crafting;
			for (Bus bus : Bus.values()) {
				if (site.part(bus) instanceof RuleIOBusPart io && io.lastMovedAmount() > 0
						|| site.part(bus) instanceof RuleStorageBusPart storage && storage.lastMovedAmount() > 0) {
					moves++;
				}
			}
		}

		private void run(Event event) {
			Bus bus = Bus.values()[random.nextInt(Bus.values().length)];
			StockKeeperBlockEntity keeper = site.keeper();
			switch (event) {
				case RULES -> {
					if (keeper != null) {
						keeper.setRuleItem(0, AEItemKey.of(Items.IRON_INGOT));
						keeper.setRuleTarget(0, random.nextInt(400));
						keeper.setRuleOptions(0, RuleOptions.NONE.withMax(chance(2) ? 0 : 1 + random.nextInt(500))
								.withRefill(random.nextBoolean()));
						keeper.runRules();
					}
				}
				case CARDS -> cards(bus);
				case STOCK -> stock();
				case TAKE -> take();
				case HOLD_BACK -> {
					if (site.part(bus) instanceof RuleIOBusPart io) {
						Item item = randomItem();
						int amount = Math.min(100, site.pocket.getOrDefault(item, 0));
						site.pocket.merge(item, -amount, Integer::sum);
						io.holdBack(AEItemKey.of(item), amount);
					}
				}
				case POWER -> site.set(site.power, chance(2) ? Blocks.STONE : AEBlocks.CREATIVE_ENERGY_CELL.block());
				case LOW_POWER -> {
					site.set(site.power, AEBlocks.ENERGY_CELL.block());
					TestCompat.charge((EnergyCellBlockEntity) site.level.getBlockEntity(site.power), 50 + random.nextInt(400));
				}
				case CHANNELS -> site.set(site.ninth, site.level.getBlockState(site.ninth).isAir()
						? AEBlocks.INTERFACE.block() : Blocks.AIR);
				case BREAK_BUS -> {
					if (site.part(bus) != null) {
						var part = site.part(bus);
						List<ItemStack> drops = new ArrayList<>();
						part.addAdditionalDrops(drops, true);
						PartHelper.getPartHost(site.level, site.cable(bus)).removePart(part);
						Platform.spawnDrops(site.level, site.cable(bus), drops);
					}
				}
				case BREAK_CABLE -> site.level.destroyBlock(site.cable(bus), true);
				case BREAK_KEEPER -> site.level.destroyBlock(site.keeperPos, true);
				case BREAK_DRIVE -> site.level.destroyBlock(drive(), true);
				case BREAK_CHEST -> {
					BlockPos pos = site.containers().get(random.nextInt(site.containers().size()));
					site.level.destroyBlock(pos, true);
				}
				case CELL_OUT -> {
					DriveBlockEntity drive = site.drive(drive());
					if (drive != null) {
						// AE2 12 forgets what it has not written down yet of the other cells when one is taken out.
						for (int slot = 0; slot < drive.getCellCount(); slot++) {
							drive.getInternalInventory().getStackInSlot(slot);
						}
						ItemStack cell = drive.getInternalInventory().extractItem(random.nextInt(2), 1, false);
						Block.popResource(site.level, site.nearDrive, cell);
					}
				}
				case RELOAD_CABLE -> site.reload(site.cable(bus));
				case RELOAD_KEEPER -> site.reload(site.keeperPos);
				case RELOAD_DRIVE -> site.reload(drive());
				case UNLOAD_FAR, UNLOAD_HOME, UNLOAD_ALL -> {
					site.connectFarDrive(event != Event.UNLOAD_FAR);
					unloading = true;
					away = random.nextInt(60);
					site.loadFar(event == Event.UNLOAD_HOME);
					site.loadHome(event == Event.UNLOAD_FAR);
				}
				case STATION -> {
					if (site.level.getBlockEntity(site.station) == null) {
						site.set(site.station, SecurityContent.block.get());
						((SecurityStationBlockEntity) site.level.getBlockEntity(site.station)).placedBy(owner);
					} else {
						site.level.destroyBlock(site.station, false);
					}
				}
				case PAUSE -> wait = 60;
			}
		}

		private BlockPos drive() {
			return chance(2) ? site.nearDrive : site.farDrive;
		}

		private Item randomItem() {
			return chance(5) ? Items.IRON_BLOCK : ChaosSite.ITEMS[random.nextInt(ChaosSite.ITEMS.length)];
		}

		/** New rules for a bus, and sometimes a limit or a bound. */
		private void cards(Bus bus) {
			if (!(site.part(bus) instanceof IUpgradeableObject upgraded)) {
				return;
			}
			TestCompat.clear(upgraded.getUpgrades());
			upgraded.getUpgrades().addItems(chance(3) ? BusNetwork.filterCard(true)
					: BusNetwork.filterCard(false, Rule.of(RuleKind.ITEM, chance(2) ? "iron_ingot" : "gold_ingot", true),
							Rule.of(RuleKind.ITEM, "iron_block", true)));
			if (bus == Bus.REGULATED || chance(3)) {
				upgraded.getUpgrades().addItems(RegulatorTests.regulator(random.nextInt(120)));
			}
			upgraded.getUpgrades().addItems(AEItems.SPEED_CARD.stack(1 + random.nextInt(2)));
			if (upgraded instanceof RuleIOBusPart io) {
				io.setPriority(random.nextInt(3) - 1);
				io.setBoundEnabled(chance(3));
			}
		}

		/** From the pocket into a container, as far as it fits. */
		private void stock() {
			var pos = site.containers().get(random.nextInt(site.containers().size()));
			if (!(site.level.getBlockEntity(pos) instanceof Container container)) {
				return;
			}
			Item item = randomItem();
			for (int slot = 0; slot < container.getContainerSize(); slot++) {
				int amount = Math.min(64, site.pocket.getOrDefault(item, 0));
				if (amount > 0 && container.getItem(slot).isEmpty()) {
					container.setItem(slot, new ItemStack(item, amount));
					site.pocket.merge(item, -amount, Integer::sum);
				}
			}
		}

		/** From the network into the pocket, or back into the network. */
		private void take() {
			IGrid grid = site.keeper() == null ? null : site.keeper().node().getGrid();
			if (grid == null) {
				return;
			}
			var network = grid.getStorageService().getInventory();
			Item item = randomItem();
			if (chance(2)) {
				long amount = network.insert(AEItemKey.of(item), site.pocket.getOrDefault(item, 0), Actionable.MODULATE,
						IActionSource.empty());
				site.pocket.merge(item, (int) -amount, Integer::sum);
			} else {
				long amount = network.extract(AEItemKey.of(item), random.nextInt(300), Actionable.MODULATE,
						IActionSource.empty());
				site.pocket.merge(item, (int) amount, Integer::sum);
			}
		}

		/** Picks up what lies around and puts back what is missing. */
		void repair() {
			note("repair");
			for (ItemEntity entity : site.onTheGround()) {
				ItemStack stack = entity.getItem();
				if (stack.is(StockContent.block.get().asItem()) && site.keeper() == null) {
					site.set(site.keeperPos, StockContent.block.get());
					TestCompat.placedFrom(site.keeper(), stack);
					site.keeper().getUpgrades().addItems(AEItems.SPEED_CARD.stack(4));
				} else if (StorageCells.getCellInventory(stack, null) != null) {
					if (!insertCell(stack)) {
						continue;
					}
				} else if (stack.is(StockContent.block.get().asItem())) {
					continue;
				} else {
					site.pocket.merge(stack.getItem(), stack.getCount(), Integer::sum);
				}
				entity.discard();
			}
			for (Bus bus : Bus.values()) {
				if (site.level.getBlockState(site.faced(bus)).isAir()) {
					site.set(site.faced(bus), bus.faced);
				}
				if (site.place(bus)) {
					cards(bus);
				}
			}
			if (site.level.getBlockState(site.keeperPos.below()).isAir()) {
				site.set(site.keeperPos.below(), Blocks.BARREL);
			}
			if (chance(2)) {
				restore();
			}
		}

		void restore() {
			site.set(site.power, AEBlocks.CREATIVE_ENERGY_CELL.block());
			site.set(site.ninth, Blocks.AIR);
		}

		private boolean insertCell(ItemStack cell) {
			for (BlockPos pos : new BlockPos[] { site.nearDrive, site.farDrive }) {
				if (site.drive(pos) == null) {
					site.set(pos, AEBlocks.DRIVE.block());
				}
				for (int slot = 0; slot < 2; slot++) {
					if (site.drive(pos).getInternalInventory().getStackInSlot(slot).isEmpty()) {
						site.drive(pos).getInternalInventory().setItemDirect(slot, cell.copy());
						return true;
					}
				}
			}
			return false;
		}
	}

	static void chaos(GameTestHelper helper, int seed) {
		Run run = new Run(helper, seed);
		ChaosSite site = run.site;
		site.build();
		site.pocket.put(Items.IRON_INGOT, 900);
		site.pocket.put(Items.IRON_BLOCK, 60);
		site.pocket.put(Items.GOLD_INGOT, 600);
		helper.startSequence()
				.thenIdle(BusNetwork.BOOT_TICKS)
				.thenExecute(() -> {
					run.expected = site.count();
					for (Bus bus : Bus.values()) {
						run.cards(bus);
					}
				})
				.thenExecuteFor(TICKS, run::tick)
				.thenExecute(() -> {
					check(helper, run.moves > 0, "the parts did nothing");
					site.clear();
				})
				.thenSucceed();
	}

	private HardeningRound50Tests() {
	}
}
