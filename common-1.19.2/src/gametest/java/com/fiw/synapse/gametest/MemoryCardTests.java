package com.fiw.synapse.gametest;

import appeng.api.util.AEColor;
import static com.fiw.synapse.gametest.StockKeeperTests.check;

import com.fiw.synapse.bus.BusContent;
import com.fiw.synapse.bus.RuleExportBusPart;
import com.fiw.synapse.core.RuleOptions;
import com.fiw.synapse.crafting.CraftingWatchdogPart;
import com.fiw.synapse.crafting.WatchdogContent;
import com.fiw.synapse.emitter.AnalogLevelEmitterPart;
import com.fiw.synapse.emitter.EmitterContent;
import com.fiw.synapse.holo.HoloContent;
import com.fiw.synapse.holo.HoloTerminalBlockEntity;
import com.fiw.synapse.stock.StockContent;
import com.fiw.synapse.stock.StockKeeperBlockEntity;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

import appeng.api.config.Settings;
import appeng.api.config.SortOrder;
import appeng.api.config.ViewItems;
import appeng.api.parts.IPartItem;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.GenericStack;
import appeng.api.util.IConfigManager;
import appeng.core.definitions.AEItems;
import appeng.items.tools.MemoryCardItem;
import appeng.parts.AEBasePart;

/** AE2's Memory Card on our parts: it copies every setting, and clearing it leaves nothing behind. */
final class MemoryCardTests {
	private static final AEItemKey IRON = AEItemKey.of(Items.IRON_INGOT);

	@SuppressWarnings("unchecked")
	static void copiesAnalogEmitter(GameTestHelper helper) {
		AnalogLevelEmitterPart emitter = AutomationNetwork.build(helper,
				(IPartItem<AnalogLevelEmitterPart>) EmitterContent.item.get());
		helper.runAfterDelay(AutomationNetwork.BOOT_TICKS, () -> {
			emitter.getConfig().setStack(0, new GenericStack(IRON, 1));
			emitter.setBounds(10, 200);
			ItemStack card = copy(helper, emitter);
			emitter.getConfig().setStack(0, null);
			emitter.setBounds(0, 1);
			paste(helper, emitter, card);
			check(helper, IRON.equals(emitter.watchedKey()), "watches " + emitter.watchedKey());
			check(helper, emitter.lower() == 10 && emitter.upper() == 200,
					"bounds " + emitter.lower() + " to " + emitter.upper());
			clears(helper, card);
			helper.succeed();
		});
	}

	@SuppressWarnings("unchecked")
	static void copiesWatchdog(GameTestHelper helper) {
		CraftingWatchdogPart watchdog = AutomationNetwork.build(helper,
				(IPartItem<CraftingWatchdogPart>) WatchdogContent.item.get());
		helper.runAfterDelay(AutomationNetwork.BOOT_TICKS, () -> {
			watchdog.getConfig().setStack(0, new GenericStack(IRON, 1));
			watchdog.setSeconds(45);
			ItemStack card = copy(helper, watchdog);
			watchdog.getConfig().setStack(0, null);
			watchdog.setSeconds(90);
			paste(helper, watchdog, card);
			check(helper, IRON.equals(watchdog.filter()), "filters " + watchdog.filter());
			check(helper, watchdog.seconds() == 45, "waits " + watchdog.seconds() + " s");
			clears(helper, card);
			helper.succeed();
		});
	}

	/** The bound's number already travels as AE2's priority; its switch must come along. */
	static void copiesPriorityBound(GameTestHelper helper) {
		RuleExportBusPart bus = BusNetwork.build(helper, BusContent.exportBus.get());
		helper.runAfterDelay(BusNetwork.BOOT_TICKS, () -> {
			bus.setPriority(7);
			bus.setBoundEnabled(true);
			ItemStack card = copy(helper, bus);
			bus.setPriority(0);
			bus.setBoundEnabled(false);
			paste(helper, bus, card);
			check(helper, bus.getPriority() == 7 && bus.boundEnabled(),
					"bound " + bus.getPriority() + ", on: " + bus.boundEnabled());
			clears(helper, card);
			helper.succeed();
		});
	}

	/** Rules, their options and the Speed Cards go to another keeper; the items inside stay. */
	static void copiesStockKeeper(GameTestHelper helper) {
		BlockPos from = new BlockPos(1, 1, 1);
		BlockPos to = new BlockPos(3, 1, 1);
		helper.setBlock(from, StockContent.block.get());
		helper.setBlock(to, StockContent.block.get());
		StockKeeperBlockEntity source = StockKeeperBlockEntity.class.cast(TestCompat.at(helper, from));
		StockKeeperBlockEntity target = StockKeeperBlockEntity.class.cast(TestCompat.at(helper, to));
		source.setRuleItem(2, IRON);
		source.setRuleTarget(2, 333);
		source.setRuleOptions(2, RuleOptions.NONE.withMax(500));
		source.getUpgrades().addItems(AEItems.SPEED_CARD.stack(2));
		target.setRuleItem(0, AEItemKey.of(Items.DIRT));
		ServerPlayer player = SecurityNetwork.player(helper, "keeper_card");
		player.getInventory().setItem(9, AEItems.SPEED_CARD.stack(2));
		ItemStack card = AEItems.MEMORY_CARDS.stack(AEColor.TRANSPARENT);
		click(helper, player, card, from, true);
		click(helper, player, card, to, false);
		check(helper, target.rules().key(0) == null && IRON.equals(target.rules().key(2)), "the rules did not move");
		check(helper, target.rules().target(2) == 333 && target.rules().options(2).max() == 500,
				"keeps " + target.rules().target(2) + ", at most " + target.rules().options(2).max());
		check(helper, target.getInstalledUpgrades(AEItems.SPEED_CARD) == 2,
				"speed cards: " + target.getInstalledUpgrades(AEItems.SPEED_CARD));
		check(helper, IRON.equals(source.rules().key(2)), "the first keeper lost its rule");
		clears(helper, card);
		helper.succeed();
	}

	/** Sorting and view mode go to another Holo Terminal, as between AE2's own terminals. */
	static void copiesHoloTerminal(GameTestHelper helper) {
		BlockPos from = new BlockPos(1, 1, 1);
		BlockPos to = new BlockPos(3, 1, 1);
		helper.setBlock(from, HoloContent.block.get());
		helper.setBlock(to, HoloContent.block.get());
		IConfigManager source = HoloTerminalBlockEntity.class.cast(TestCompat.at(helper, from)).getConfigManager();
		IConfigManager target = HoloTerminalBlockEntity.class.cast(TestCompat.at(helper, to)).getConfigManager();
		source.putSetting(Settings.SORT_BY, SortOrder.AMOUNT);
		source.putSetting(Settings.VIEW_MODE, ViewItems.CRAFTABLE);
		ServerPlayer player = SecurityNetwork.player(helper, "holo_card");
		ItemStack card = AEItems.MEMORY_CARDS.stack(AEColor.TRANSPARENT);
		click(helper, player, card, from, true);
		click(helper, player, card, to, false);
		check(helper, target.getSetting(Settings.SORT_BY) == SortOrder.AMOUNT,
				"sorted by " + target.getSetting(Settings.SORT_BY));
		check(helper, target.getSetting(Settings.VIEW_MODE) == ViewItems.CRAFTABLE,
				"shows " + target.getSetting(Settings.VIEW_MODE));
		check(helper, player.containerMenu == player.inventoryMenu, "the card opened the screen");
		clears(helper, card);
		helper.succeed();
	}

	private static void click(GameTestHelper helper, ServerPlayer player, ItemStack card, BlockPos relative,
			boolean sneak) {
		BlockPos pos = helper.absolutePos(relative);
		player.setPos(Vec3.atBottomCenterOf(pos.south(2)));
		player.setItemInHand(InteractionHand.MAIN_HAND, card);
		player.setShiftKeyDown(sneak);
		// Held items stay unused while sneaking unless the item itself lets the block have the click.
		player.gameMode.useItemOn(player, helper.getLevel(), card, InteractionHand.MAIN_HAND,
				new BlockHitResult(Vec3.atCenterOf(pos), Direction.SOUTH, pos, false));
	}

	/** Sneak and right-click, as a player saves a machine's settings. */
	private static ItemStack copy(GameTestHelper helper, AEBasePart part) {
		ItemStack card = AEItems.MEMORY_CARDS.stack(AEColor.TRANSPARENT);
		use(helper, part, card, true);
		check(helper, card.hasTag(), "nothing was saved on the card");
		return card;
	}

	private static void paste(GameTestHelper helper, AEBasePart part, ItemStack card) {
		use(helper, part, card, false);
	}

	private static void use(GameTestHelper helper, AEBasePart part, ItemStack card, boolean sneak) {
		Player player = SecurityNetwork.player(helper, "memory_card");
		player.setItemInHand(InteractionHand.MAIN_HAND, card);
		player.setShiftKeyDown(sneak);
		check(helper, sneak ? part.onShiftActivate(player, InteractionHand.MAIN_HAND, Vec3.ZERO)
				: part.onActivate(player, InteractionHand.MAIN_HAND, Vec3.ZERO), "the part ignored the card");
	}

	/** Sneaking with the card in the air. */
	private static void clears(GameTestHelper helper, ItemStack card) {
		Player player = SecurityNetwork.player(helper, "memory_card");
		player.setItemInHand(InteractionHand.MAIN_HAND, card);
		player.setShiftKeyDown(true);
		card.use(helper.getLevel(), player, InteractionHand.MAIN_HAND);
		ItemStack left = player.getMainHandItem();
		check(helper, ((MemoryCardItem) left.getItem()).getData(left).isEmpty(), "left on the cleared card: " + left.getTag());
	}

	private MemoryCardTests() {
	}
}
