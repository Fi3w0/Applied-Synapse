package com.fiw.synapse.neoforge.gametest;

import static com.fiw.synapse.neoforge.gametest.StockKeeperTests.check;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

import com.fiw.synapse.ring.RingContent;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;

import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;

/** The ring in its slot goes where the rest of the inventory goes at death, also into the graves of other mods. */
final class RingDeathTests {
	/** A grave mod that empties the list of drops, ahead of listeners without a priority (Fiw Graves may be). */
	static void graveTakesDrops(GameTestHelper helper) {
		dieWithGrave(helper, false);
	}

	static void graveTakesDropsWhenFull(GameTestHelper helper) {
		dieWithGrave(helper, true);
	}

	private static void dieWithGrave(GameTestHelper helper, boolean full) {
		ServerPlayer player = wearer(helper, full);
		List<ItemStack> grave = new ArrayList<>();
		Consumer<LivingDropsEvent> collect = event -> {
			if (event.getEntity() == player) {
				event.getDrops().forEach(drop -> grave.add(drop.getItem()));
				event.getDrops().clear();
			}
		};
		NeoForge.EVENT_BUS.addListener(EventPriority.HIGH, LivingDropsEvent.class, collect);
		kill(helper, player, true);
		NeoForge.EVENT_BUS.unregister(collect);
		check(helper, grave.stream().filter(RingDeathTests::isRing).count() == 1, "in the grave: " + grave);
		check(helper, loose(helper).isEmpty() && RingContent.slot.get(player).isEmpty(), "a ring beside the grave");
		leave(helper, player);
		helper.succeed();
	}

	/** A grave mod that empties the inventory as the death begins (Your Items Are Safe). */
	static void graveTakesInventory(GameTestHelper helper) {
		ServerPlayer player = wearer(helper, false);
		List<ItemStack> grave = new ArrayList<>();
		Consumer<LivingDeathEvent> collect = event -> {
			if (event.getEntity() == player) {
				for (int slot = 0; slot < player.getInventory().getContainerSize(); slot++) {
					grave.add(player.getInventory().removeItemNoUpdate(slot));
				}
			}
		};
		NeoForge.EVENT_BUS.addListener(LivingDeathEvent.class, collect);
		kill(helper, player, true);
		NeoForge.EVENT_BUS.unregister(collect);
		check(helper, grave.stream().filter(RingDeathTests::isRing).count() == 1, "in the grave: " + grave);
		check(helper, loose(helper).isEmpty(), "a ring beside the grave");
		leave(helper, player);
		helper.succeed();
	}

	/** Another mod saves the player: the ring is back on the finger and nowhere else. */
	static void deathCalledOff(GameTestHelper helper) {
		ServerPlayer player = wearer(helper, false);
		Consumer<LivingDeathEvent> save = event -> {
			if (event.getEntity() == player) {
				player.setHealth(1);
				event.setCanceled(true);
			}
		};
		NeoForge.EVENT_BUS.addListener(LivingDeathEvent.class, save);
		kill(helper, player, false);
		NeoForge.EVENT_BUS.unregister(save);
		check(helper, isRing(RingContent.slot.get(player)), "the ring is off");
		check(helper, !player.getInventory().contains(RingDeathTests::isRing), "a second ring in the inventory");
		leave(helper, player);
		helper.succeed();
	}

	/** Beside a real grave mod: nothing lies around, neither the ring nor what was in the inventory. */
	static void besideGraveMod(GameTestHelper helper) {
		ServerPlayer player = wearer(helper, false);
		// Your Items Are Safe builds its chest from the planks a player carries.
		player.getInventory().setItem(1, new ItemStack(Items.OAK_PLANKS, 64));
		kill(helper, player, true);
		helper.startSequence().thenIdle(10).thenExecute(() -> {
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

	/** A new player takes no damage until the client says it has loaded. */
	private static void kill(GameTestHelper helper, ServerPlayer player, boolean dies) {
		player.connection.markClientLoaded();
		player.hurtServer(player.level(), player.damageSources().genericKill(), Float.MAX_VALUE);
		check(helper, (player.getHealth() <= 0) == dies, dies ? "the player lives" : "the player died");
	}

	private static void leave(GameTestHelper helper, ServerPlayer player) {
		helper.getLevel().getServer().getPlayerList().remove(player);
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
