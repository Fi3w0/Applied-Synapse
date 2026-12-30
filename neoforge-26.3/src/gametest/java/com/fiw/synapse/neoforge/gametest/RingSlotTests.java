package com.fiw.synapse.neoforge.gametest;

import static com.fiw.synapse.neoforge.gametest.StockKeeperTests.check;

import com.fiw.synapse.ring.MeRingItem;
import com.fiw.synapse.ring.RingActionPayload;
import com.fiw.synapse.ring.RingActionPayload.Action;
import com.fiw.synapse.ring.RingContent;
import com.fiw.synapse.ring.RingEquipSlot;

import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;

/** Game tests of the ring's slot in the player's inventory menu. */
final class RingSlotTests {
	/** A player's first hotbar slot in the inventory menu. */
	private static final int HOTBAR = InventoryMenu.USE_ROW_SLOT_START;

	private RingSlotTests() {
	}

	/** The slot follows vanilla's slots, takes only a ring, and shift-click moves it both ways. */
	static void inventorySlot(GameTestHelper helper) {
		Player player = helper.makeMockPlayer(GameType.SURVIVAL);
		InventoryMenu menu = player.inventoryMenu;
		int ring = InventoryMenu.SHIELD_SLOT + 1;
		check(helper, menu.slots.size() == ring + 1 && RingEquipSlot.is(menu.getSlot(ring)), "no ring slot");
		check(helper, !menu.getSlot(ring).mayPlace(new ItemStack(Items.STICK)), "the slot takes a stick");

		player.getInventory().setItem(0, new ItemStack(Items.STICK));
		menu.clicked(HOTBAR, 0, ContainerInput.QUICK_MOVE, player);
		check(helper, RingContent.slot.get(player).isEmpty(), "a stick was shift-clicked into the slot");

		player.getInventory().setItem(1, new ItemStack(RingContent.ring.get()));
		menu.clicked(HOTBAR + 1, 0, ContainerInput.QUICK_MOVE, player);
		check(helper, MeRingItem.isRing(RingContent.slot.get(player)), "the ring did not go in");
		check(helper, player.getInventory().getItem(1).isEmpty(), "the ring stayed in the hotbar");

		menu.clicked(ring, 0, ContainerInput.QUICK_MOVE, player);
		check(helper, RingContent.slot.get(player).isEmpty(), "the ring did not come out");
		check(helper, player.getInventory().contains(MeRingItem::isRing), "the ring was lost");
		helper.succeed();
	}

	/** The open key puts a held ring on when none is worn, and the ring is saved with the player. */
	static void heldAndSaved(GameTestHelper helper) {
		Player player = helper.makeMockPlayer(GameType.SURVIVAL);
		player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(RingContent.ring.get()));
		RingActionPayload.of(Action.OPEN_SCREEN).apply(player);
		check(helper, MeRingItem.isRing(RingContent.slot.get(player)), "the held ring was not put on");
		check(helper, player.getOffhandItem().isEmpty(), "the ring was copied, not moved");

		var registries = helper.getLevel().registryAccess();
		TagValueOutput saved = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, registries);
		player.saveWithoutId(saved);
		Player loaded = helper.makeMockPlayer(GameType.SURVIVAL);
		loaded.load(TagValueInput.create(ProblemReporter.DISCARDING, registries, saved.buildResult()));
		check(helper, MeRingItem.isRing(loaded.inventoryMenu.getSlot(InventoryMenu.SHIELD_SLOT + 1).getItem()),
				"the ring was not saved");
		helper.succeed();
	}
}
