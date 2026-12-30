package com.fiw.synapse.gametest;

import static com.fiw.synapse.gametest.StockKeeperTests.check;

import java.util.List;

import com.fiw.synapse.ring.RingContent;
import com.fiw.synapse.ring.RingDeath;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;

/** The ring in its slot goes where the rest of the inventory goes at death, also into the graves of other mods. */
final class RingDeathTests {
	/** Without a grave mod the ring lies on the ground with the rest, once, also when no slot was free for it. */
	static void falls(GameTestHelper helper) {
		fallsOnce(helper, false);
	}

	static void fallsWhenFull(GameTestHelper helper) {
		fallsOnce(helper, true);
	}

	private static void fallsOnce(GameTestHelper helper, boolean full) {
		ServerPlayer player = wearer(helper, full);
		kill(helper, player, true);
		check(helper, loose(helper).size() == 1 && RingContent.slot.get(player).isEmpty(), "rings: " + loose(helper));
		loose(helper).forEach(ItemEntity::discard);
		leave(helper, player);
		helper.succeed();
	}

	/** Another mod saves the player: the ring is back on the finger and nowhere else. */
	static void calledOff(GameTestHelper helper) {
		ServerPlayer player = wearer(helper, false);
		RingDeath.begins(player);
		check(helper, player.getInventory().contains(ring()) && RingContent.slot.get(player).isEmpty(), "not stowed");
		RingDeath.calledOff(player);
		check(helper, isRing(RingContent.slot.get(player)), "the ring is off");
		check(helper, !player.getInventory().contains(ring()), "a second ring in the inventory");
		leave(helper, player);
		helper.succeed();
	}

	/** Beside a real grave mod: nothing lies around, neither the ring nor what was in the inventory. */
	static void besideGraveMod(GameTestHelper helper) {
		ServerPlayer player = wearer(helper, false);
		// Your Items Are Safe builds its chest from the planks a player carries.
		player.getInventory().setItem(1, new ItemStack(Items.OAK_PLANKS, 64));
		kill(helper, player, true);
		// On the test server a grave of Universal Graves bursts a tick later, with or without a ring in it.
		helper.startSequence().thenIdle(Loader.loaded("universal-graves") ? 0 : 10).thenExecute(() -> {
			check(helper, around(helper, Items.DIAMOND).isEmpty(), "this grave mod leaves items on the ground");
			check(helper, loose(helper).isEmpty() && RingContent.slot.get(player).isEmpty(), "the ring is not in the grave");
			leave(helper, player);
		}).thenSucceed();
	}

	private static ServerPlayer wearer(GameTestHelper helper, boolean full) {
		for (BlockPos pos : BlockPos.betweenClosed(-2, 0, -2, 2, 0, 2)) {
			helper.setBlock(pos, Blocks.STONE);
		}
		ServerPlayer player = TestConnections.join(helper, "RingDeath", sent -> {
		});
		player.setGameMode(GameType.SURVIVAL);
		BlockPos at = helper.absolutePos(new BlockPos(0, 1, 0));
		player.setPos(at.getX() + 0.5, at.getY(), at.getZ() + 0.5);
		player.getInventory().clearContent();
		for (int slot = 0; slot < (full ? 36 : 1); slot++) {
			player.getInventory().setItem(slot, new ItemStack(Items.DIAMOND));
		}
		if (full) {
			player.getInventory().setItem(Inventory.SLOT_OFFHAND, new ItemStack(Items.DIAMOND));
		}
		RingContent.slot.set(player, new ItemStack(RingContent.ring.get()));
		return player;
	}

	private static void kill(GameTestHelper helper, ServerPlayer player, boolean dies) {
		player.hurt(DamageSource.OUT_OF_WORLD, Float.MAX_VALUE);
		check(helper, (player.getHealth() <= 0) == dies, dies ? "the player lives" : "the player died");
	}

	private static void leave(GameTestHelper helper, ServerPlayer player) {
		helper.getLevel().getServer().getPlayerList().remove(player);
	}

	private static ItemStack ring() {
		return new ItemStack(RingContent.ring.get());
	}

	private static boolean isRing(ItemStack stack) {
		return stack.is(RingContent.ring.get());
	}

	private static List<ItemEntity> loose(GameTestHelper helper) {
		return around(helper, RingContent.ring.get());
	}

	private static List<ItemEntity> around(GameTestHelper helper, Item item) {
		return helper.getLevel().getEntitiesOfClass(ItemEntity.class,
				new AABB(helper.absolutePos(BlockPos.ZERO)).inflate(6), entity -> entity.getItem().is(item));
	}

	private RingDeathTests() {
	}
}
