package com.fiw.synapse.neoforge.gametest;

import static com.fiw.synapse.neoforge.gametest.RingRig.BOOT_TICKS;
import static com.fiw.synapse.neoforge.gametest.RingRig.card;
import static com.fiw.synapse.neoforge.gametest.RingRig.energy;
import static com.fiw.synapse.neoforge.gametest.RingRig.worn;
import static com.fiw.synapse.neoforge.gametest.StockKeeperTests.check;

import com.fiw.synapse.AppliedSynapse;
import com.fiw.synapse.core.ring.RingSettings;
import com.fiw.synapse.ring.MeRingItem;
import com.fiw.synapse.ring.RingCard;
import com.fiw.synapse.ring.RingContent;
import com.fiw.synapse.ring.RingLink;
import com.fiw.synapse.ring.RingMenu;
import com.fiw.synapse.ring.RingOptions;
import com.fiw.synapse.ring.RingService;
import com.fiw.synapse.ring.RingStatus;

import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;

import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.transfer.access.ItemAccess;
import net.neoforged.neoforge.transfer.transaction.Transaction;

import appeng.api.config.Actionable;
import appeng.core.definitions.AEItems;

/** Game tests of the ME Ring itself: link and range, battery and cards, the ring screen. */
final class RingTests {
	private RingTests() {
	}

	/** Online next to the access point; out of range 40 blocks away; unlinked without a link. */
	static void linkAndRange(GameTestHelper helper) {
		RingRig rig = RingRig.build(helper);
		helper.startSequence().thenIdle(BOOT_TICKS).thenExecute(() -> {
			ItemStack ring = rig.ring();
			Player player = rig.wearer(ring);
			check(helper, RingLink.check(player, ring).status() == RingStatus.ONLINE, "not online in range");
			player.setPos(player.getX() + 40, player.getY(), player.getZ());
			check(helper, RingLink.check(player, ring).status() == RingStatus.OUT_OF_RANGE, "online out of range");
			ItemStack unlinked = new ItemStack(RingContent.ring.get());
			check(helper, RingLink.check(player, unlinked).status() == RingStatus.UNLINKED, "linked without a link");
		}).thenSucceed();
	}

	/** Energy cards grow the battery; the Creative Energy Card never drains; cards fit only once and only here. */
	static void batteryAndCards(GameTestHelper helper) {
		RingSettings settings = RingContent.settings.get();
		ItemStack ring = new ItemStack(RingContent.ring.get());
		MeRingItem item = (MeRingItem) ring.getItem();
		var cards = MeRingItem.cards(ring);
		check(helper, cards.addItems(new ItemStack(RingContent.singularityEnergyCard.get())).isEmpty(), "refused");
		check(helper, cards.getStackInSlot(MeRingItem.BATTERY_SLOT).is(RingContent.singularityEnergyCard.get()),
				"the energy card is not in the battery slot");
		check(helper, !cards.addItems(new ItemStack(RingContent.denseEnergyCard.get())).isEmpty(),
				"a second energy card went into a card slot");
		check(helper, !cards.isItemValid(MeRingItem.BATTERY_SLOT, new ItemStack(card(RingCard.HUD))),
				"a function card fits the battery slot");
		// The HUD card has a slot of its own, and only it goes there. In an older ring it may be in a card slot.
		ItemStack hud = new ItemStack(card(RingCard.HUD));
		check(helper, !cards.isItemValid(0, hud) && cards.isItemValid(MeRingItem.HUD_SLOT, hud), "the HUD card's slot");
		check(helper, !cards.isItemValid(MeRingItem.HUD_SLOT, new ItemStack(card(RingCard.RECHARGE))),
				"another card fits the HUD slot");
		ItemStack older = new ItemStack(RingContent.ring.get());
		MeRingItem.cards(older).setItemDirect(0, hud.copy());
		check(helper, MeRingItem.active(older, RingCard.HUD), "a HUD card in a card slot stopped working");
		check(helper, !MeRingItem.cards(older).isItemValid(MeRingItem.HUD_SLOT, hud), "a second HUD card fits");
		double expected = settings.battery() * settings.batteryMultiplier(0, 0, 1);
		check(helper, Math.abs(item.getAEMaxPower(ring) - expected) < 1, "battery " + item.getAEMaxPower(ring));
		// A function card fits once; AE2's Speed Card does not fit at all.
		check(helper, cards.addItems(new ItemStack(card(RingCard.AUTO_FEED))).isEmpty(), "auto-feed refused");
		check(helper, !cards.addItems(new ItemStack(card(RingCard.AUTO_FEED))).isEmpty(), "two auto-feed cards");
		check(helper, !cards.addItems(AEItems.SPEED_CARD.stack()).isEmpty(), "a speed card fit");
		check(helper, !MeRingItem.creative(ring), "creative without the card");
		check(helper, item.getAECurrentPower(ring) == 0, "an empty ring has power");

		ItemStack creative = new ItemStack(RingContent.ring.get());
		MeRingItem.cards(creative).addItems(new ItemStack(RingContent.creativeEnergyCard.get()));
		check(helper, MeRingItem.creative(creative), "not creative");
		check(helper, MeRingItem.use(creative, 1e9), "creative ring refused to pay");
		check(helper, item.getAECurrentPower(creative) == item.getAEMaxPower(creative), "creative ring drained");
		helper.succeed();
	}

	/** Each update charges idle energy for active cards only; an empty battery stops the cards. */
	static void idleCostAndNoPower(GameTestHelper helper) {
		RingRig rig = RingRig.build(helper);
		helper.startSequence().thenIdle(BOOT_TICKS).thenExecute(() -> {
			ItemStack ring = rig.ring(card(RingCard.AUTO_FEED), card(RingCard.HUD), card(RingCard.ROCKET_SUPPLY));
			MeRingItem.setOptions(ring, RingOptions.DEFAULT.toggle(RingCard.ROCKET_SUPPLY));
			Player player = rig.wearer(ring);
			double before = energy(ring);
			RingService.update(player);
			double spent = before - energy(worn(player));
			double expected = RingContent.settings.get().idleCost(2);
			check(helper, Math.abs(spent - expected) < 1e-6, "spent " + spent + ", expected " + expected);

			// Out of power: a hungry player is not fed.
			rig.insert(Items.BREAD, 4);
			ItemStack empty = rig.ring(card(RingCard.AUTO_FEED));
			((MeRingItem) empty.getItem()).extractAEPower(empty, Double.MAX_VALUE, Actionable.MODULATE);
			Player hungry = rig.wearer(empty);
			hungry.getFoodData().setFoodLevel(4);
			RingService.update(hungry);
			check(helper, hungry.getFoodData().getFoodLevel() == 4, "fed with an empty battery");
			check(helper, rig.stored(Items.BREAD) == 4, "bread was taken");
		}).thenSucceed();
	}

	/** The ring screen puts a ring in the ring slot and a card in the ring; it refuses other items. */
	static void menuSlots(GameTestHelper helper) {
		Player player = helper.makeMockPlayer(GameType.SURVIVAL);
		RingMenu menu = new RingMenu(1, player.getInventory());
		menu.setCarried(new ItemStack(card(RingCard.HUD)));
		menu.clicked(1 + MeRingItem.HUD_SLOT, 0, ContainerInput.PICKUP, player);
		check(helper, menu.getCarried().is(card(RingCard.HUD)), "a card went in with no ring worn");
		menu.setCarried(new ItemStack(Items.DIAMOND));
		menu.clicked(0, 0, ContainerInput.PICKUP, player);
		check(helper, RingContent.slot.get(player).isEmpty(), "a diamond went into the ring slot");

		menu.setCarried(new ItemStack(RingContent.ring.get()));
		menu.clicked(0, 0, ContainerInput.PICKUP, player);
		check(helper, MeRingItem.isRing(RingContent.slot.get(player)), "the ring did not go in");
		menu.setCarried(new ItemStack(card(RingCard.HUD)));
		menu.clicked(1 + MeRingItem.HUD_SLOT, 0, ContainerInput.PICKUP, player);
		check(helper, menu.getCarried().isEmpty(), "the card stayed on the cursor");
		check(helper, MeRingItem.installed(RingContent.slot.get(player), RingCard.HUD), "the card is not in the ring");

		// Taking the ring out takes its cards with it.
		menu.clicked(0, 0, ContainerInput.PICKUP, player);
		check(helper, MeRingItem.installed(menu.getCarried(), RingCard.HUD), "the card stayed behind");
		check(helper, menu.getSlot(1 + MeRingItem.HUD_SLOT).getItem().isEmpty(), "card slots show a card with no ring worn");
		helper.succeed();
	}

	/** Shift-click puts a ring and a card on and takes them off again. */
	static void menuShiftClick(GameTestHelper helper) {
		Player player = helper.makeMockPlayer(GameType.SURVIVAL);
		RingMenu menu = new RingMenu(1, player.getInventory());
		int first = RingMenu.OWN_SLOTS;
		menu.getSlot(first).set(new ItemStack(RingContent.ring.get()));
		menu.clicked(first, 0, ContainerInput.QUICK_MOVE, player);
		check(helper, MeRingItem.isRing(RingContent.slot.get(player)), "the ring did not go in");
		menu.getSlot(first).set(new ItemStack(card(RingCard.HUD), 3));
		menu.clicked(first, 0, ContainerInput.QUICK_MOVE, player);
		check(helper, MeRingItem.installed(RingContent.slot.get(player), RingCard.HUD), "the card did not go in");
		check(helper, menu.getSlot(first).getItem().getCount() == 2, "more than one card left the stack");
		menu.clicked(1 + MeRingItem.HUD_SLOT, 0, ContainerInput.QUICK_MOVE, player);
		check(helper, !MeRingItem.installed(RingContent.slot.get(player), RingCard.HUD), "the card did not come out");
		check(helper, player.getInventory().countItem(card(RingCard.HUD)) == 3, "a card was lost or doubled");
		menu.clicked(0, 0, ContainerInput.QUICK_MOVE, player);
		check(helper, RingContent.slot.get(player).isEmpty(), "the ring did not come off");
		check(helper, player.getInventory().countItem(RingContent.ring.get()) == 1, "the ring was lost or doubled");
		helper.succeed();
	}

	/** Every ring recipe loads; the Creative Energy Card has none. */
	static void recipes(GameTestHelper helper) {
		var recipes = helper.getLevel().getServer().getRecipeManager();
		for (String id : new String[] { "me_ring", "auto_feed_card", "hud_card", "arrow_supply_card",
				"totem_backup_card", "rocket_supply_card", "quick_deposit_card", "recharge_card", "overflow_card", "loadout_card",
				"lamplighter_card", "dense_energy_card",
				"singularity_energy_card",
				"charging_pylon" }) {
			check(helper, recipes.byKey(ResourceKey.create(Registries.RECIPE, AppliedSynapse.id(id))).isPresent(),
					"no recipe " + id);
		}
		check(helper, recipes.byKey(ResourceKey.create(Registries.RECIPE, AppliedSynapse.id("creative_energy_card")))
				.isEmpty(), "the creative card has a recipe");
		helper.succeed();
	}

	/** Other mods' chargers fill the ring through the energy capability, like AE2's wireless terminals. */
	static void chargesThroughTheEnergyCapability(GameTestHelper helper) {
		ItemStack ring = new ItemStack(RingContent.ring.get());
		ItemAccess access = ItemAccess.forStack(ring);
		var energy = access.getCapability(Capabilities.Energy.ITEM);
		check(helper, energy != null, "the ring has no energy capability");
		try (Transaction transaction = Transaction.openRoot()) {
			check(helper, energy.insert(1000, transaction) > 0, "the ring took no energy");
			transaction.commit();
		}
		double power = ((MeRingItem) ring.getItem()).getAECurrentPower(access.getResource().toStack());
		check(helper, power > 0, "the ring holds " + power);
		helper.succeed();
	}
}
