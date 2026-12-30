package com.fiw.synapse.neoforge.gametest;

import static com.fiw.synapse.neoforge.gametest.StockKeeperTests.check;

import java.util.List;
import java.util.function.Supplier;

import com.fiw.synapse.crafting.queue.CraftingQueueContent;
import com.fiw.synapse.holo.HoloContent;
import com.fiw.synapse.holo.HoloTerminalBlock;
import com.fiw.synapse.machine.NetworkBlockEntity;
import com.fiw.synapse.pylon.PylonContent;
import com.fiw.synapse.security.SecurityContent;
import com.fiw.synapse.stock.StockContent;
import com.fiw.synapse.stock.StockKeeperBlockEntity;
import com.fiw.synapse.stock.StoredContents;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

import appeng.api.stacks.AEItemKey;
import appeng.core.definitions.AEItems;

/** Sneak and right-click with a wrench takes our blocks down, as it does with every AE2 block. */
final class WrenchTests {
	private static final BlockPos POS = new BlockPos(2, 1, 2);

	static void dismantlesEveryBlock(GameTestHelper helper) {
		List<Supplier<? extends Block>> blocks = List.of(StockContent.block, CraftingQueueContent.block,
				SecurityContent.block, HoloContent.block, PylonContent.block);
		for (Supplier<? extends Block> block : blocks) {
			helper.setBlock(POS, block.get());
			ServerPlayer player = SecurityNetwork.player(helper, "wrench");
			click(helper, player, POS, true);
			check(helper, helper.getBlockState(POS).isAir(), block.get() + " is still there");
			check(helper, player.getInventory().countItem(block.get().asItem()) == 1,
					"got " + player.getInventory().countItem(block.get().asItem()) + " of " + block.get());
		}
		helper.succeed();
	}

	/** What the keeper stores stays on the item once, and its Speed Cards come out once. */
	static void keepsStockKeeperContents(GameTestHelper helper) {
		helper.setBlock(POS, StockContent.block.get());
		StockKeeperBlockEntity keeper = helper.getBlockEntity(POS, StockKeeperBlockEntity.class);
		ItemStack filled = new ItemStack(StockContent.block.get());
		filled.set(StockContent.storedContents.get(),
				new StoredContents(List.of(new StoredContents.Entry(AEItemKey.of(Items.IRON_INGOT), 40))));
		keeper.applyComponentsFromItemStack(filled);
		keeper.getUpgrades().addItems(AEItems.SPEED_CARD.stack(2));
		ServerPlayer player = SecurityNetwork.player(helper, "wrench");
		click(helper, player, POS, true);
		check(helper, helper.getBlockState(POS).isAir(), "the keeper is still there");
		ItemStack taken = player.getInventory().getNonEquipmentItems().stream()
				.filter(stack -> stack.is(StockContent.block.get().asItem())).findFirst().orElse(ItemStack.EMPTY);
		check(helper, filled.get(StockContent.storedContents.get()).equals(taken.get(StockContent.storedContents.get())),
				"the item holds " + taken.get(StockContent.storedContents.get()));
		int cards = player.getInventory().countItem(AEItems.SPEED_CARD.asItem());
		for (ItemEntity drop : helper.getLevel().getEntitiesOfClass(ItemEntity.class,
				new AABB(helper.absolutePos(POS)).inflate(2))) {
			check(helper, drop.getItem().is(AEItems.SPEED_CARD.asItem()), "dropped " + drop.getItem());
			cards += drop.getItem().getCount();
		}
		check(helper, cards == 2, "speed cards: " + cards);
		helper.succeed();
	}

	/** Negative: a stranger's wrench does not take a Security Station, and no sneaking means no dismantling. */
	static void respectsTheGuard(GameTestHelper helper) {
		ServerPlayer owner = SecurityNetwork.player(helper, "wrench_owner");
		SecurityNetwork.station(helper, POS, owner);
		ServerPlayer stranger = SecurityNetwork.player(helper, "wrench_stranger");
		click(helper, stranger, POS, true);
		check(helper, helper.getBlockState(POS).is(SecurityContent.block.get()), "a stranger took the station");
		check(helper, stranger.getInventory().countItem(SecurityContent.block.get().asItem()) == 0, "and got the item");
		click(helper, owner, POS, false);
		check(helper, helper.getBlockState(POS).is(SecurityContent.block.get()), "taken without sneaking");
		click(helper, owner, POS, true);
		check(helper, helper.getBlockState(POS).isAir(), "the owner could not take the station");
		helper.succeed();
	}

	/** Without sneaking the Holo Terminal turns; a block with no front stays as it is. */
	static void turnsTheHoloTerminal(GameTestHelper helper) {
		helper.setBlock(POS, HoloContent.block.get());
		var before = helper.getBlockState(POS).getValue(HoloTerminalBlock.FACING);
		ServerPlayer player = SecurityNetwork.player(helper, "wrench_turn");
		click(helper, player, POS, false);
		var after = helper.getBlockState(POS).getValue(HoloTerminalBlock.FACING);
		check(helper, after == before.getClockWise(), "turned from " + before + " to " + after);
		helper.succeed();
	}

	/** A name from an anvil shows on the placed block and comes back on the item. */
	static void keepsAnvilNames(GameTestHelper helper) {
		Component name = Component.literal("Iron keeper");
		for (Supplier<? extends Block> block : List.<Supplier<? extends Block>>of(StockContent.block,
				CraftingQueueContent.block, SecurityContent.block, HoloContent.block, PylonContent.block)) {
			helper.setBlock(POS, block.get());
			NetworkBlockEntity entity = helper.getBlockEntity(POS, NetworkBlockEntity.class);
			ItemStack named = new ItemStack(block.get());
			named.set(DataComponents.CUSTOM_NAME, name);
			entity.applyComponentsFromItemStack(named);
			check(helper, entity.getDisplayName().equals(name), block.get() + " is called " + entity.getDisplayName());
			ServerPlayer player = SecurityNetwork.player(helper, "wrench_name");
			click(helper, player, POS, true);
			check(helper, player.getInventory().getNonEquipmentItems().stream()
					.anyMatch(stack -> stack.is(block.get().asItem()) && name.equals(stack.get(DataComponents.CUSTOM_NAME))),
					block.get() + " lost its name");
		}
		helper.succeed();
	}

	static void click(GameTestHelper helper, ServerPlayer player, BlockPos relative, boolean sneak) {
		click(helper, player, relative, sneak, AEItems.CERTUS_QUARTZ_WRENCH.stack());
	}

	static void click(GameTestHelper helper, ServerPlayer player, BlockPos relative, boolean sneak, ItemStack wrench) {
		BlockPos pos = helper.absolutePos(relative);
		player.setPos(Vec3.atBottomCenterOf(pos.south(2)));
		player.setItemInHand(InteractionHand.MAIN_HAND, wrench);
		player.setShiftKeyDown(sneak);
		player.gameMode.useItemOn(player, helper.getLevel(), wrench, InteractionHand.MAIN_HAND,
				new BlockHitResult(Vec3.atCenterOf(pos), Direction.SOUTH, pos, false));
	}

	private WrenchTests() {
	}
}
