package com.fiw.synapse.neoforge.gametest;

import static com.fiw.synapse.neoforge.gametest.StockKeeperTests.check;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

import com.fiw.synapse.ring.MeRingItem;
import com.fiw.synapse.ring.QuickDeposit;
import com.fiw.synapse.ring.RingCard;
import com.fiw.synapse.ring.RingContent;
import com.fiw.synapse.ring.RingService;

import net.minecraft.core.GlobalPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;

import appeng.api.config.Actionable;
import appeng.api.features.GridLinkables;
import appeng.api.networking.security.IActionSource;
import appeng.api.parts.PartHelper;
import appeng.api.stacks.AEItemKey;
import appeng.api.storage.StorageCells;
import appeng.blockentity.networking.EnergyCellBlockEntity;
import appeng.core.definitions.AEBlocks;
import appeng.core.definitions.AEItems;
import appeng.util.Platform;

/**
 * Hardening round 58: the Harvesting Plane and the ring's cards at work while their network fills up, loses power,
 * its cell, its blocks and its chunks. Round 50 did the same for the Stock Keeper and the Rule buses.
 */
final class HardeningRound58Tests {
	/** Ticks with both chunks there; loading them takes as long as it takes. */
	private static final int TICKS = 1400;

	/** Fills a slot, so the cards find no room, and is not counted. */
	private static final Item FILLER = Items.WOODEN_SWORD;

	/** What happens: up to RING_USE everyday use, then what goes wrong. */
	private enum Event {
		GROW, TREES, TAKE, STORE, RING_CARDS, RING_USE,
		POWER, LOW_POWER, MODULES, BREAK_PLANE, BREAK_CABLE, BREAK_DRIVE, BREAK_ACCESS_POINT, CELL_OUT,
		RELOAD_CABLE, RELOAD_DRIVE, LET_GO_HOME, LET_GO_FIELD, LET_GO_ALL, PAUSE
	}

	/**
	 * The plane's chunk is let go while the field beside it is still loaded. Minecraft keeps such a chunk in memory
	 * and AE2 goes on ticking the plane, but what the drive takes in is not saved: the wheat would be lost.
	 */
	static void planeRestsWhenOnlyItsFieldIsLoaded(GameTestHelper helper) {
		FarmSite site = new FarmSite(helper.getLevel(), 600);
		Player nobody = helper.makeMockPlayer(GameType.SURVIVAL);
		long[] ripe = new long[1];
		site.build();
		site.drive().getInternalInventory().setItemDirect(0, AEItems.ITEM_CELL_64K.stack());
		helper.startSequence()
				.thenIdle(BusNetwork.BOOT_TICKS)
				.thenWaitUntil(() -> check(helper, site.plane().isActive(), "the plane is not active"))
				.thenExecute(() -> {
					site.loadField(0);
					site.loadHome(-1);
				})
				.thenWaitUntil(() -> check(helper, !site.level.isLoaded(site.cable), "the plane's chunk is still loaded"))
				.thenExecute(() -> {
					site.plant(0);
				})
				// Light still spreads into the plane's chunk, which would have it saved once more.
				.thenIdle(20)
				.thenExecute(() -> {
					site.level.getChunkSource().save(true);
					site.plant(CropBlock.MAX_AGE);
					ripe[0] = site.wheat(true);
				})
				.thenIdle(100)
				.thenExecute(() -> site.loadField(-1))
				.thenWaitUntil(() -> check(helper, site.isGone(), "still in memory"))
				.thenIdle(20)
				.thenExecute(() -> {
					site.loadHome(2);
					site.loadField(2);
				})
				.thenWaitUntil(() -> check(helper, site.isComplete(), "not back"))
				.thenExecute(() -> {
					long wheat = site.count(nobody).get(Items.WHEAT.toString());
					check(helper, ripe[0] == 10 && wheat == ripe[0], wheat + " wheat of " + ripe[0]);
				})
				.thenWaitUntil(() -> check(helper, site.items(nobody).get(AEItemKey.of(Items.WHEAT)) == ripe[0],
						"the plane did not go on"))
				.thenExecute(site::clear)
				.thenSucceed();
	}

	private static final class Run {
		private final GameTestHelper helper;
		private final FarmSite site;
		private final Random random;
		private final Player player;
		private final Deque<String> trace = new ArrayDeque<>();
		private Map<String, Long> expected;
		private long seeds;
		private long ripe;
		private int wait;
		private int away = -1;
		private int harvests;
		private int ringMoves;
		private int ticks;
		private String failure;

		Run(GameTestHelper helper, int seed) {
			this.helper = helper;
			site = new FarmSite(helper.getLevel(), seed);
			random = new Random(seed);
			player = helper.makeMockPlayer(GameType.SURVIVAL);
			player.setPos(site.cable.getX() - 2, site.cable.getY(), site.cable.getZ());
			player.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.ELYTRA));
		}

		private boolean chance(int in) {
			return random.nextInt(in) == 0;
		}

		void start() {
			site.pocket.put(Items.COBBLESTONE, 7000);
			site.pocket.put(Items.ARROW, 200);
			site.pocket.put(Items.FIREWORK_ROCKET, 200);
			site.pocket.put(Items.TOTEM_OF_UNDYING, 20);
			site.pocket.put(Items.MUSHROOM_STEW, 60);
			ringCards();
			expected = site.count(player);
			seeds = site.seeds(player);
		}

		/** One tick; true at the first fault, or when it ran long enough and both the plane and the ring did something. */
		boolean tick() {
			step();
			return failure != null || ticks >= TICKS && harvests > 0 && ringMoves > 0;
		}

		private void step() {
			if (away >= 0) {
				// A ring goes on being used while the chunks go.
				if (chance(3)) {
					useRing();
				}
				if (away-- > 0) {
					return;
				}
				note("back");
				site.loadHome(2);
				site.loadField(2);
			}
			if (!site.isComplete()) {
				return;
			}
			ticks++;
			site.holdDrops();
			long nowRipe = site.wheat(true);
			if (nowRipe > ripe) {
				// Grown by itself. Between two ticks nothing is harvested and ripe again.
				expected.merge(Items.WHEAT.toString(), nowRipe - ripe, Long::sum);
			} else if (nowRipe < ripe) {
				harvests++;
			}
			verify("");
			if (wait-- <= 0) {
				wait = random.nextInt(12);
				if (chance(2)) {
					repair();
				}
				Event event = Event.values()[random.nextInt(chance(3) ? Event.values().length : Event.POWER.ordinal())];
				note(event.name());
				run(event);
				if (away < 0) {
					verify("at once ");
				}
			}
			ripe = site.wheat(true);
		}

		private void verify(String when) {
			Map<String, Long> found = site.count(player);
			long seedsNow = site.seeds(player);
			if (failure == null && !found.equals(expected)) {
				failure = "expected " + expected + ", " + when + "found " + found + " after " + trace;
			} else if (failure == null && seedsNow < seeds) {
				failure = when + seedsNow + " seeds and plants of " + seeds + " after " + trace;
			}
			seeds = seedsNow;
		}

		private void note(String what) {
			trace.add(helper.getTick() + " " + what);
			if (trace.size() > 12) {
				trace.remove();
			}
		}

		private void run(Event event) {
			switch (event) {
				case GROW -> {
					long before = site.wheat(true);
					seeds += site.plant(CropBlock.MAX_AGE);
					expected.merge(Items.WHEAT.toString(), site.wheat(true) - before, Long::sum);
				}
				case TREES -> expected.merge(Items.OAK_LOG.toString(), (long) site.plantTrees(), Long::sum);
				case TAKE -> move(false);
				case STORE -> move(true);
				case RING_CARDS -> ringCards();
				case RING_USE -> {
					emptyHands();
					for (int use = 0; use < 4; use++) {
						useRing();
					}
				}
				case POWER -> site.set(site.power, Blocks.STONE.defaultBlockState());
				case LOW_POWER -> {
					site.set(site.power, AEBlocks.ENERGY_CELL.block().defaultBlockState());
					((EnergyCellBlockEntity) site.level.getBlockEntity(site.power)).injectAEPower(
							20 + random.nextInt(200), Actionable.MODULATE);
				}
				case MODULES -> {
					if (site.plane() != null) {
						site.modules(chance(2), chance(2), chance(2));
					}
				}
				case BREAK_PLANE -> {
					if (site.plane() != null) {
						List<ItemStack> drops = new ArrayList<>();
						site.plane().addAdditionalDrops(drops, true);
						site.plane().clearContent();
						PartHelper.getPartHost(site.level, site.cable).removePart(site.plane());
						Platform.spawnDrops(site.level, site.cable, drops);
					}
				}
				case BREAK_CABLE -> site.level.destroyBlock(site.cable, true);
				case BREAK_DRIVE -> site.level.destroyBlock(site.drive, true);
				case BREAK_ACCESS_POINT -> site.level.destroyBlock(site.accessPoint, true);
				case CELL_OUT -> {
					if (site.drive() != null) {
						Block.popResource(site.level, site.drive,
								site.drive().getInternalInventory().extractItem(0, 1, false));
					}
				}
				case RELOAD_CABLE -> site.reload(site.cable);
				case RELOAD_DRIVE -> site.reload(site.drive);
				case LET_GO_HOME, LET_GO_FIELD, LET_GO_ALL -> {
					away = random.nextInt(80);
					site.loadHome(event == Event.LET_GO_FIELD ? random.nextInt(2) : -1);
					site.loadField(event == Event.LET_GO_HOME ? random.nextInt(2) : -1);
				}
				case PAUSE -> wait = 60;
			}
		}

		/** Between the pocket and the network. */
		private void move(boolean in) {
			if (site.grid() == null) {
				return;
			}
			var network = site.grid().getStorageService().getInventory();
			network.extract(AEItemKey.of(FILLER), Long.MAX_VALUE, Actionable.MODULATE, IActionSource.empty());
			Item item = FarmSite.ITEMS[random.nextInt(FarmSite.ITEMS.length)];
			long moved = in
					? -network.insert(AEItemKey.of(item), site.pocket.getOrDefault(item, 0), Actionable.MODULATE,
							IActionSource.empty())
					: network.extract(AEItemKey.of(item), random.nextInt(chance(2) ? 7000 : 100), Actionable.MODULATE, IActionSource.empty());
			site.pocket.merge(item, (int) moved, Integer::sum);
		}

		/** A fresh ring with four of the cards that move items, and sometimes hardly any power. */
		private void ringCards() {
			ItemStack ring = new ItemStack(RingContent.ring.get());
			GridLinkables.get(ring.getItem()).link(ring, GlobalPos.of(site.level.dimension(), site.accessPoint));
			List<RingCard> cards = new ArrayList<>(List.of(RingCard.AUTO_FEED, RingCard.ARROW_SUPPLY,
					RingCard.TOTEM_BACKUP, RingCard.ROCKET_SUPPLY, RingCard.QUICK_DEPOSIT));
			Collections.shuffle(cards, random);
			cards.stream().limit(MeRingItem.CARD_SLOTS)
					.forEach(card -> MeRingItem.cards(ring).addItems(new ItemStack(RingContent.card(card))));
			((MeRingItem) ring.getItem()).injectAEPower(ring, chance(4) ? 30 : Double.MAX_VALUE, Actionable.MODULATE);
			RingContent.slot.set(player, ring);
		}

		private void useRing() {
			Map<Item, Integer> before = carried();
			switch (random.nextInt(6)) {
				case 0 -> QuickDeposit.press(player);
				case 1 -> player.getProjectile(new ItemStack(Items.BOW));
				case 2 -> {
					player.getFoodData().setFoodLevel(4);
					RingService.update(player);
				}
				case 3 -> {
					player.startFallFlying();
					RingService.update(player);
					player.stopFallFlying();
				}
				case 4 -> {
					RingContent.totemReady.set(player, 0L);
					RingRig.totemUsed(player);
					RingService.tick(player);
				}
				default -> {
					if (chance(2)) {
						emptyHands();
					} else {
						fillHands();
					}
					return;
				}
			}
			if (!carried().equals(before)) {
				ringMoves++;
			}
		}

		private Map<Item, Integer> carried() {
			Map<Item, Integer> all = new HashMap<>();
			PlayersSite.stacks(player.getInventory()).forEach(stack -> all.merge(stack.getItem(), stack.getCount(), Integer::sum));
			return all;
		}

		private void emptyHands() {
			for (int slot = 0; slot < player.getInventory().getContainerSize(); slot++) {
				ItemStack stack = player.getInventory().getItem(slot);
				if (!stack.is(Items.ELYTRA) && !stack.isEmpty()) {
					site.pocket.merge(stack.getItem(), stack.getCount(), Integer::sum);
					player.getInventory().setItem(slot, ItemStack.EMPTY);
				}
			}
		}

		/** Every slot but the armor and the offhand. */
		private void fillHands() {
			for (int slot = 0; slot < 36; slot++) {
				if (!player.getInventory().getItem(slot).isEmpty()) {
					continue;
				}
				Item item = FarmSite.ITEMS[random.nextInt(FarmSite.ITEMS.length)];
				int amount = Math.min(item.getDefaultMaxStackSize(), site.pocket.getOrDefault(item, 0));
				if (amount > 0 && chance(2)) {
					player.getInventory().setItem(slot, new ItemStack(item, amount));
					site.pocket.merge(item, -amount, Integer::sum);
				} else {
					player.getInventory().setItem(slot, new ItemStack(FILLER));
				}
			}
		}

		void repair() {
			note("repair");
			site.repair();
			for (ItemEntity entity : site.onTheGround()) {
				ItemStack stack = entity.getItem();
				if (StorageCells.getCellInventory(stack, null) == null) {
					site.pocket.merge(stack.getItem(), stack.getCount(), Integer::sum);
					entity.discard();
				} else if (site.drive().getInternalInventory().getStackInSlot(0).isEmpty()) {
					site.drive().getInternalInventory().setItemDirect(0, stack.copy());
					entity.discard();
				}
			}
		}
	}

	static void chaos(GameTestHelper helper, int seed) {
		Run run = new Run(helper, seed);
		run.site.build();
		run.site.drive().getInternalInventory().setItemDirect(0, AEItems.ITEM_CELL_1K.stack());
		helper.startSequence()
				.thenIdle(BusNetwork.BOOT_TICKS)
				.thenExecute(run::start)
				.thenWaitUntil(() -> check(helper, run.tick(), "still running: " + run.ticks + " ticks, " + run.harvests
						+ " harvests, " + run.ringMoves + " moves by the ring"))
				.thenExecute(() -> {
					check(helper, run.failure == null, "" + run.failure);
					RingService.forget(run.player);
					run.site.clear();
				})
				.thenSucceed();
	}

	private HardeningRound58Tests() {
	}
}
