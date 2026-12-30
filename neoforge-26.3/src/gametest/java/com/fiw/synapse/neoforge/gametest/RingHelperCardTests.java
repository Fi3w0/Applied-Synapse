package com.fiw.synapse.neoforge.gametest;

import static com.fiw.synapse.neoforge.gametest.RingRig.BOOT_TICKS;
import static com.fiw.synapse.neoforge.gametest.RingRig.card;
import static com.fiw.synapse.neoforge.gametest.RingRig.energy;
import static com.fiw.synapse.neoforge.gametest.RingRig.worn;
import static com.fiw.synapse.neoforge.gametest.StockKeeperTests.check;

import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;

import com.fiw.synapse.ring.Loadout;
import com.fiw.synapse.ring.LoadoutSlot;
import com.fiw.synapse.ring.RingCard;
import com.fiw.synapse.ring.RingContent;
import com.fiw.synapse.ring.RingService;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.Blocks;

import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.BlockEvent;

/** Game tests of the Overflow, Loadout and Lamplighter cards against a real network. */
final class RingHelperCardTests {
	private static final int STORAGE_TICKS = 3;

	private RingHelperCardTests() {
	}

	private static ItemEntity drop(Player player, Item item, int count) {
		return new ItemEntity(player.level(), player.getX(), player.getY(), player.getZ(), new ItemStack(item, count));
	}

	/** Only a full inventory sends pickups on, and only those the player may take. */
	static void overflow(GameTestHelper helper) {
		RingRig rig = RingRig.build(helper);
		helper.startSequence().thenIdle(BOOT_TICKS).thenExecute(() -> {
			Player player = rig.wearer(rig.ring(card(RingCard.OVERFLOW)));
			ItemEntity first = drop(player, Items.DIAMOND, 5);
			first.playerTouch(player);
			check(helper, player.getInventory().countItem(Items.DIAMOND) == 5 && rig.stored(Items.DIAMOND) == 0,
					"with room the item must go to the inventory");
			player.getInventory().clearContent();
			for (int slot = 0; slot < player.getInventory().getNonEquipmentItems().size(); slot++) {
				player.getInventory().setItem(slot, new ItemStack(Items.STONE, 64));
			}
			double before = energy(worn(player));
			ItemEntity more = drop(player, Items.DIAMOND, 7);
			more.playerTouch(player);
			check(helper, more.isRemoved() && rig.stored(Items.DIAMOND) == 7, "stored " + rig.stored(Items.DIAMOND));
			double each = RingContent.settings.get().energyPerItem();
			check(helper, before - energy(worn(player)) == 7 * each, "the ring paid " + (before - energy(worn(player))));

			ItemEntity delayed = drop(player, Items.DIAMOND, 1);
			delayed.setDefaultPickUpDelay();
			delayed.playerTouch(player);
			ItemEntity reserved = drop(player, Items.DIAMOND, 1);
			reserved.setTarget(UUID.randomUUID());
			reserved.playerTouch(player);
			check(helper, !delayed.isRemoved() && !reserved.isRemoved() && rig.stored(Items.DIAMOND) == 7,
					"took an item that was not for this player yet");
			SwitchedOff.during("overflow_card", () -> drop(player, Items.DIAMOND, 1).playerTouch(player));
			check(helper, rig.stored(Items.DIAMOND) == 7, "worked while an admin had it off");
		}).thenSucceed();
	}

	/** Saves, refills what is gone, takes a worn tool for the saved one, and leaves other items alone. */
	static void loadout(GameTestHelper helper) {
		RingRig rig = RingRig.build(helper);
		Player[] player = new Player[1];
		helper.startSequence().thenIdle(BOOT_TICKS).thenExecute(() -> {
			player[0] = rig.wearer(rig.ring(card(RingCard.LOADOUT)));
			var inventory = player[0].getInventory();
			inventory.setItem(0, new ItemStack(Items.IRON_PICKAXE));
			inventory.setItem(1, new ItemStack(Items.COBBLESTONE, 40));
			inventory.setItem(2, new ItemStack(Items.TORCH, 16));
			inventory.setItem(3, new ItemStack(Items.SHULKER_BOX));
			Loadout.save(player[0]);
			List<LoadoutSlot> saved = worn(player[0]).get(RingContent.loadout.get());
			check(helper, saved != null && saved.size() == 3, "saved " + saved);
			inventory.clearContent();
			inventory.setItem(1, new ItemStack(Items.COBBLESTONE, 10));
			inventory.setItem(2, new ItemStack(Items.APPLE));
			ItemStack used = new ItemStack(Items.IRON_PICKAXE);
			used.setDamageValue(20);
			rig.insert(appeng.api.stacks.AEItemKey.of(used), 1);
			rig.insert(Items.COBBLESTONE, 100);
			rig.insert(Items.TORCH, 100);
		}).thenIdle(STORAGE_TICKS).thenExecute(() -> {
			Loadout.refill(player[0]);
			var inventory = player[0].getInventory();
			check(helper, inventory.getItem(0).is(Items.IRON_PICKAXE) && inventory.getItem(0).getDamageValue() == 20,
					"pickaxe " + inventory.getItem(0));
			check(helper, inventory.getItem(1).getCount() == 40 && rig.stored(Items.COBBLESTONE) == 70,
					"cobblestone " + inventory.getItem(1) + ", stored " + rig.stored(Items.COBBLESTONE));
			check(helper, inventory.getItem(2).is(Items.APPLE) && rig.stored(Items.TORCH) == 100,
					"another item in the slot was touched: " + inventory.getItem(2));
			double before = energy(worn(player[0]));
			Loadout.refill(player[0]);
			check(helper, energy(worn(player[0])) == before && rig.stored(Items.COBBLESTONE) == 70,
					"a full hotbar took more");
		}).thenSucceed();
	}

	/** One torch in a dark room, none where it is lit, while sneaking or where placing is refused. */
	static void lamplighter(GameTestHelper helper) {
		RingRig rig = RingRig.build(helper);
		BlockPos feet = new BlockPos(3, 1, 3);
		for (BlockPos pos : BlockPos.betweenClosed(2, 0, 2, 4, 3, 4)) {
			helper.setBlock(pos, Blocks.STONE);
		}
		helper.setBlock(feet, Blocks.AIR);
		helper.setBlock(feet.above(), Blocks.AIR);
		Player[] player = new Player[1];
		BlockPos at = helper.absolutePos(feet);
		helper.startSequence().thenIdle(BOOT_TICKS).thenExecute(() -> {
			rig.insert(Items.TORCH, 10);
			player[0] = rig.wearer(rig.ring(card(RingCard.LAMPLIGHTER)));
			player[0].setOnGround(true);
			check(helper, helper.getLevel().getBrightness(LightLayer.BLOCK, at) == 0, "the room is not dark");
			player[0].setShiftKeyDown(true);
			RingService.update(player[0]);
			player[0].setShiftKeyDown(false);
			helper.assertBlockPresent(Blocks.AIR, feet);
			Consumer<BlockEvent.EntityPlaceEvent> claim = event -> {
				if (event.getPos().equals(at)) {
					event.setCanceled(true);
				}
			};
			NeoForge.EVENT_BUS.addListener(EventPriority.NORMAL, false, BlockEvent.EntityPlaceEvent.class, claim);
			try {
				RingService.update(player[0]);
			} finally {
				NeoForge.EVENT_BUS.unregister(claim);
			}
			helper.assertBlockPresent(Blocks.AIR, feet);
			check(helper, rig.stored(Items.TORCH) == 10, "a refused torch was lost: " + rig.stored(Items.TORCH));
			RingService.update(player[0]);
			var placed = helper.getBlockState(feet);
			check(helper, placed.is(Blocks.TORCH) || placed.is(Blocks.WALL_TORCH), "no torch but " + placed);
			check(helper, rig.stored(Items.TORCH) == 9, "torches " + rig.stored(Items.TORCH));
		}).thenIdle(20).thenExecute(() -> {
			player[0].setPos(at.getX() + 0.5, at.getY() + 1, at.getZ() + 0.5);
			RingService.update(player[0]);
			check(helper, rig.stored(Items.TORCH) == 9, "a second torch beside the first");
		}).thenSucceed();
	}
}
