package com.fiw.synapse.neoforge.gametest;

import static com.fiw.synapse.neoforge.gametest.RingRig.card;
import static com.fiw.synapse.neoforge.gametest.StockKeeperTests.check;

import com.fiw.synapse.ring.RingCard;
import com.fiw.synapse.ring.RingService;

import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import com.fiw.synapse.ItemStackTemplate;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;

import appeng.api.config.Actionable;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.AEKey;
import appeng.api.stacks.KeyCounter;
import appeng.api.storage.MEStorage;
import appeng.blockentity.storage.DriveBlockEntity;
import appeng.me.storage.NetworkStorage;

/**
 * Hardening round 34 (ME Ring): a deadly meal must neither duplicate the dropped ring back into
 * the dead wearer's slot, nor hand rockets to the dead wearer, nor trap eating leftovers inside
 * the dead player's inventory when the network refuses inserts.
 */
final class HardeningRound34RingTests {
	private HardeningRound34RingTests() {
	}

	private static AEItemKey deadlyMeal() {
		ItemStack meal = new ItemStack(OddItems.deadlyMeal);
		meal.set(DataComponents.FOOD, new net.minecraft.world.food.FoodProperties(6, 1, false, 1.6F,
				java.util.Optional.of(new ItemStack(Items.BOWL)), java.util.List.of()));
		return AEItemKey.of(meal);
	}

	/** A network that holds one deadly meal and takes nothing. */
	private static void mountMeal(RingRig rig, AEItemKey mealKey) {
		MEStorage extractOnly = new MEStorage() {
			long count = 1;

			@Override
			public long extract(AEKey what, long amount, Actionable mode, IActionSource source) {
				long taken = mealKey.equals(what) ? Math.min(amount, count) : 0;
				if (mode == Actionable.MODULATE) {
					count -= taken;
				}
				return taken;
			}

			@Override
			public void getAvailableStacks(KeyCounter out) {
				out.add(mealKey, count);
			}

			@Override
			public Component getDescription() {
				return Component.literal("extract-only-meal");
			}
		};
		((NetworkStorage) rig.grid().getStorageService().getInventory()).mount(10, extractOnly);
		rig.grid().getStorageService().invalidateCache();
	}

	/**
	 * When Auto-feed kills the wearer without keepInventory, the dropped ring must stay out of
	 * the slot (no duplication) and Rocket Supply must not hand rockets to the corpse.
	 */
	static void deadlyMealDropsRingAndSkipsRockets(GameTestHelper helper) {
		RingRig rig = RingRig.build(helper);
		AEItemKey mealKey = deadlyMeal();
		helper.startSequence()
				.thenIdle(RingRig.BOOT_TICKS)
				.thenExecute(() -> {
					mountMeal(rig, mealKey);
					rig.insert(Items.FIREWORK_ROCKET, 10);
				})
				.thenIdle(3)
				.thenExecute(() -> {
					Player player = rig.wearer(rig.ring(card(RingCard.AUTO_FEED), card(RingCard.ROCKET_SUPPLY)));
					player.getFoodData().setFoodLevel(6);
					player.startFallFlying();
					RingService.update(player);
					check(helper, player.isDeadOrDying(), "deadly meal did not kill the wearer");
					check(helper, RingRig.worn(player).isEmpty(),
							"dropped ring was written back into the dead wearer's slot");
					check(helper, player.getOffhandItem().isEmpty() && rig.stored(Items.FIREWORK_ROCKET) == 10,
							"rockets handed to dead wearer: offhand=" + player.getOffhandItem()
									+ " stored=" + rig.stored(Items.FIREWORK_ROCKET));
					RingService.forget(player);
				})
				.thenSucceed();
	}

	/**
	 * When Auto-feed kills the wearer and the meal leaves a remainder (a bowl) while the network
	 * refuses inserts (full/extract-only), the bowl must drop in the world instead of going into
	 * the dead player's inventory where respawn voids it.
	 */
	static void deadlyMealLeftoverDropsWhenNetworkFull(GameTestHelper helper) {
		RingRig rig = RingRig.build(helper);
		AEItemKey mealKey = deadlyMeal();
		helper.startSequence()
				.thenIdle(RingRig.BOOT_TICKS)
				.thenExecute(() -> {
					DriveBlockEntity.class.cast(helper.getBlockEntity(RingRig.DRIVE))
							.getInternalInventory().setItemDirect(0, ItemStack.EMPTY);
					mountMeal(rig, mealKey);
				})
				.thenIdle(3)
				.thenExecute(() -> {
					Player player = rig.wearer(rig.ring(card(RingCard.AUTO_FEED)));
					player.getFoodData().setFoodLevel(6);
					RingService.update(player);
					check(helper, player.isDeadOrDying(), "deadly meal with bowl did not kill the wearer");
					int inDeadInv = player.getInventory().countItem(Items.BOWL);
					long droppedBowls = helper.getEntities(EntityType.ITEM, new BlockPos(3, 1, 3), 4).stream()
							.filter(e -> e.getItem().is(Items.BOWL))
							.mapToLong(e -> e.getItem().getCount())
							.sum();
					check(helper, inDeadInv == 0 && droppedBowls == 1,
							"bowl trapped in dead inventory or lost: inDeadInv=" + inDeadInv
									+ " droppedBowls=" + droppedBowls);
					RingService.forget(player);
				})
				.thenSucceed();
	}
}
