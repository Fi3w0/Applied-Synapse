package com.fiw.synapse.neoforge.gametest;

import static com.fiw.synapse.neoforge.gametest.StockKeeperTests.check;

import java.util.List;

import com.fiw.synapse.bus.BusContent;
import com.fiw.synapse.card.CardContent;
import com.fiw.synapse.farming.FarmingContent;
import com.fiw.synapse.farming.HarvestPlaneMenu;
import com.fiw.synapse.filter.FilterContent;
import com.fiw.synapse.stock.StockContent;
import com.fiw.synapse.stock.StockKeeperBlockEntity;
import com.fiw.synapse.stock.StockKeeperMenu;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

import appeng.api.parts.IPartItem;
import appeng.api.parts.PartHelper;
import appeng.api.upgrades.IUpgradeableObject;
import appeng.core.definitions.AEItems;

/** AE2's two ways to install a card: sneak right-click the part, and shift-click it in the screen. */
final class CardInstallTests {
	private static final BlockPos CABLE = new BlockPos(2, 1, 2);

	static void sneakClickAndShiftClick(GameTestHelper helper) {
		Item filter = FilterContent.item.get();
		Item regulator = CardContent.regulator.get();
		Item speed = AEItems.SPEED_CARD.asItem();
		for (var bus : List.of(BusContent.importBus.get(), BusContent.exportBus.get(), BusContent.storageBus.get())) {
			List<Item> cards = bus == BusContent.storageBus.get()
					? List.of(filter, regulator)
					: List.of(filter, regulator, speed, AEItems.REDSTONE_CARD.asItem());
			sneakInsert(helper, (IPartItem<?>) bus, cards);
		}
		var plane = sneakInsert(helper, FarmingContent.plane.get(), List.of(FarmingContent.treeFellerModule.get(),
				FarmingContent.cropHarvesterModule.get(), FarmingContent.replantModule.get(),
				FarmingContent.rangeCard.get(), speed));

		Player player = helper.makeMockPlayer(GameType.SURVIVAL);
		var upgrades = plane.getUpgrades();
		upgrades.clear();
		var menu = new HarvestPlaneMenu(FarmingContent.menu.get(), 1, player.getInventory(),
				(com.fiw.synapse.farming.HarvestPlanePart) plane);
		player.getInventory().setItem(0, new ItemStack(FarmingContent.replantModule.get()));
		int slot = menu.slots.stream()
				.filter(s -> s.container == player.getInventory() && s.getContainerSlot() == 0)
				.findFirst().orElseThrow().index;
		menu.quickMoveStack(player, slot);
		check(helper, upgrades.getInstalledUpgrades(FarmingContent.replantModule.get()) == 1,
				"shift-click in the plane's screen did not install the module");
		keeperTakesSpeedCards(helper, player);
		helper.succeed();
	}

	private static void keeperTakesSpeedCards(GameTestHelper helper, Player player) {
		BlockPos at = CABLE.east(2);
		helper.setBlock(at, StockContent.block.get());
		var keeper = helper.getBlockEntity(at, StockKeeperBlockEntity.class);
		BlockPos pos = helper.absolutePos(at);
		ItemStack held = AEItems.SPEED_CARD.stack();
		player.setShiftKeyDown(true);
		player.setItemInHand(InteractionHand.MAIN_HAND, held);
		held.onItemUseFirst(new UseOnContext(player, InteractionHand.MAIN_HAND,
				new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false)));
		check(helper, keeper.getUpgrades().getInstalledUpgrades(AEItems.SPEED_CARD) == 1,
				"sneak click did not install a Speed Card in the Stock Keeper: max "
						+ keeper.getUpgrades().getMaxInstalled(AEItems.SPEED_CARD) + ", held " + held.getCount()
						+ ", sneaking " + player.isSecondaryUseActive());

		var menu = (StockKeeperMenu) keeper.createMenu(2, player.getInventory(), player);
		player.getInventory().setItem(1, AEItems.SPEED_CARD.stack(5));
		int slot = menu.slots.stream()
				.filter(s -> s.container == player.getInventory() && s.getContainerSlot() == 1)
				.findFirst().orElseThrow().index;
		menu.quickMoveStack(player, slot);
		check(helper, keeper.getUpgrades().getInstalledUpgrades(AEItems.SPEED_CARD) == 4,
				"shift-click filled " + keeper.getUpgrades().getInstalledUpgrades(AEItems.SPEED_CARD));
		check(helper, player.getInventory().getItem(1).getCount() == 2, "cards lost or duped: " + player.getInventory().getItem(1).getCount());
		check(helper, keeper.rules().key(0) == null, "a card became a rule");

		player.getInventory().setItem(2, new ItemStack(net.minecraft.world.item.Items.IRON_INGOT, 7));
		int ingots = menu.slots.stream()
				.filter(s -> s.container == player.getInventory() && s.getContainerSlot() == 2)
				.findFirst().orElseThrow().index;
		menu.quickMoveStack(player, ingots);
		check(helper, appeng.api.stacks.AEItemKey.of(net.minecraft.world.item.Items.IRON_INGOT)
				.equals(keeper.rules().key(0)), "shift-click made no rule");
		check(helper, player.getInventory().getItem(2).getCount() == 7, "shift-click took the ingots");
	}

	private static IUpgradeableObject sneakInsert(GameTestHelper helper, IPartItem<?> item, List<Item> cards) {
		BlockPos pos = helper.absolutePos(CABLE);
		helper.getLevel().removeBlock(pos, false);
		var part = (IUpgradeableObject) PartHelper.setPart(helper.getLevel(), pos, Direction.UP, null, item);
		Player player = helper.makeMockPlayer(GameType.SURVIVAL);
		player.setShiftKeyDown(true);
		// Inside the part's box on the upper face.
		var hit = new BlockHitResult(new Vec3(pos.getX() + 0.5, pos.getY() + 0.99, pos.getZ() + 0.5), Direction.UP,
				pos, false);
		for (Item card : cards) {
			ItemStack held = new ItemStack(card);
			player.setItemInHand(InteractionHand.MAIN_HAND, held);
			var result = held.onItemUseFirst(new UseOnContext(player, InteractionHand.MAIN_HAND, hit));
			check(helper, result instanceof InteractionResult.Success && part.getUpgrades().getInstalledUpgrades(card) == 1,
					"sneak click did not install " + card + " in " + item + ": " + result);
		}
		return part;
	}

	private CardInstallTests() {
	}
}
