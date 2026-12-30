package com.fiw.synapse.neoforge.gametest;

import static com.fiw.synapse.neoforge.gametest.RingRig.card;
import static com.fiw.synapse.neoforge.gametest.StockKeeperTests.check;

import java.util.List;

import com.fiw.synapse.grid.GridEnergy;
import com.fiw.synapse.pylon.ChargingPylonBlockEntity;
import com.fiw.synapse.pylon.PylonContent;
import com.fiw.synapse.ring.MeRingItem;
import com.fiw.synapse.ring.Recharge;
import com.fiw.synapse.ring.RingCard;
import com.fiw.synapse.ring.RingContent;
import com.fiw.synapse.ring.RingNetwork;
import com.fiw.synapse.ring.RingService;
import com.fiw.synapse.ring.RingSupply;
import com.fiw.synapse.ring.RocketSupply;

import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.item.component.Fireworks;

import appeng.api.config.Actionable;
import appeng.api.ids.AEComponents;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.AEKey;
import appeng.api.stacks.KeyCounter;
import appeng.api.storage.MEStorage;
import appeng.blockentity.networking.EnergyCellBlockEntity;
import appeng.core.definitions.AEBlocks;
import appeng.me.storage.NetworkStorage;

/** The ring and the Charging Pylon against other mods' items, stacks of batteries and storage that only lists. */
final class BreakRingTests {
	private static final BlockPos PYLON = new BlockPos(0, 1, 1);

	/** A meal that kills its eater drops the worn ring; the update that fed them must not put it back too. */
	static void deadlyMeal(GameTestHelper helper) {
		RingRig rig = RingRig.build(helper);
		helper.startSequence().thenIdle(RingRig.BOOT_TICKS).thenExecute(() -> rig.insert(OddItems.deadlyMeal, 1))
				.thenIdle(3).thenExecute(() -> {
					Player player = rig.wearer(rig.ring(card(RingCard.AUTO_FEED)));
					player.getFoodData().setFoodLevel(6);
					RingService.update(player);
					check(helper, player.isDeadOrDying(), "the meal did not kill");
					check(helper, RingRig.worn(player).isEmpty(), "the ring dropped and is still worn");
					RingService.forget(player);
				}).thenSucceed();
	}

	/** The rocket card must not hand rockets to a wearer the same update's meal killed: they would be lost. */
	static void deadlyMealInFlight(GameTestHelper helper) {
		RingRig rig = RingRig.build(helper);
		helper.startSequence().thenIdle(RingRig.BOOT_TICKS).thenExecute(() -> {
			rig.insert(OddItems.deadlyMeal, 1);
			rig.insert(Items.FIREWORK_ROCKET, 10);
		}).thenIdle(3).thenExecute(() -> {
			Player player = rig.wearer(rig.ring(card(RingCard.AUTO_FEED), card(RingCard.ROCKET_SUPPLY)));
			player.getFoodData().setFoodLevel(6);
			player.startFallFlying();
			RingService.update(player);
			check(helper, player.isDeadOrDying(), "the meal did not kill");
			check(helper, player.getOffhandItem().isEmpty() && rig.stored(Items.FIREWORK_ROCKET) == 10,
					"the dead wearer holds " + player.getOffhandItem());
			RingService.forget(player);
		}).thenSucceed();
	}

	/** A weapon with its own ammunition gets no arrows. */
	static void weaponWithoutArrows(GameTestHelper helper) {
		RingRig rig = RingRig.build(helper);
		helper.startSequence().thenIdle(RingRig.BOOT_TICKS).thenExecute(() -> rig.insert(Items.ARROW, 10))
				.thenIdle(3).thenExecute(() -> {
					Player player = rig.wearer(rig.ring(card(RingCard.ARROW_SUPPLY)));
					ItemStack ammo = player.getProjectile(new ItemStack(OddItems.snowballGun));
					check(helper, ammo.isEmpty(), "the snowball gun was loaded with " + ammo);
					check(helper, rig.stored(Items.ARROW) == 10 && !player.getInventory().contains(new ItemStack(Items.ARROW)),
							"arrows left the network for a weapon that cannot use them");
					check(helper, player.getProjectile(new ItemStack(Items.BOW)).is(Items.ARROW), "the bow got no arrow");
				}).thenSucceed();
	}

	/** What the network lists but cannot give out must not keep the cards from the next best thing. */
	static void listedOnly(GameTestHelper helper) {
		RingRig rig = RingRig.build(helper);
		helper.startSequence().thenIdle(RingRig.BOOT_TICKS).thenExecute(() -> {
			ListedStorage.mount(rig.grid(), AEItemKey.of(Items.COOKED_BEEF), 64);
			ListedStorage.mount(rig.grid(), AEItemKey.of(Items.ARROW), 64);
			ItemStack far = new ItemStack(Items.FIREWORK_ROCKET);
			far.set(DataComponents.FIREWORKS, new Fireworks(3, List.of()));
			ListedStorage.mount(rig.grid(), AEItemKey.of(far), 64);
			rig.insert(Items.BREAD, 10);
			rig.insert(Items.SPECTRAL_ARROW, 10);
			rig.insert(Items.FIREWORK_ROCKET, 10);
		}).thenIdle(3).thenExecute(() -> {
			Player player = rig.wearer(rig.ring(card(RingCard.AUTO_FEED), card(RingCard.ARROW_SUPPLY)));
			player.getFoodData().setFoodLevel(6);
			RingService.update(player);
			check(helper, player.getFoodData().getFoodLevel() == 11, "starving next to bread, food "
					+ player.getFoodData().getFoodLevel());
			check(helper, player.getProjectile(new ItemStack(Items.BOW)).is(Items.SPECTRAL_ARROW),
					"no spectral arrow for the bow");
			RingNetwork network = RingNetwork.connect(player);
			check(helper, RocketSupply.topUp(network, RingSupply.scan(network, false), 5, 0)
					&& player.getOffhandItem().getCount() == 5, "no rockets: " + player.getOffhandItem());
			RingService.forget(player);
		}).thenSucceed();
	}

	/** The same for tipped arrows, of which there are many kinds. */
	static void tippedListedOnly(GameTestHelper helper) {
		RingRig rig = RingRig.build(helper);
		AEItemKey[] kinds = { tipped(Potions.POISON), tipped(Potions.SLOWNESS) };
		helper.startSequence().thenIdle(RingRig.BOOT_TICKS).thenExecute(() -> {
			var network = (NetworkStorage) rig.grid().getStorageService().getInventory();
			for (AEItemKey given : kinds) {
				AEItemKey listed = given == kinds[0] ? kinds[1] : kinds[0];
				MEStorage only = new OneKind(given, listed);
				network.mount(0, only);
				rig.grid().getStorageService().invalidateCache();
				ItemStack ring = rig.ring(card(RingCard.ARROW_SUPPLY));
				MeRingItem.setOptions(ring, MeRingItem.options(ring).withTippedArrows(true));
				Player player = rig.wearer(ring);
				ItemStack arrow = player.getProjectile(new ItemStack(Items.BOW));
				network.unmount(only);
				RingService.forget(player);
				check(helper, given.matches(arrow), "wanted " + given + ", got " + arrow);
			}
		}).thenSucceed();
	}

	private static AEItemKey tipped(net.minecraft.core.Holder<net.minecraft.world.item.alchemy.Potion> potion) {
		return AEItemKey.of(PotionContents.createItemStack(Items.TIPPED_ARROW, potion));
	}

	/** Gives {@code given} and lists it with {@code listed}, which it does not give. */
	private record OneKind(AEItemKey given, AEItemKey listed) implements MEStorage {
		@Override
		public void getAvailableStacks(KeyCounter out) {
			out.add(given, 8);
			out.add(listed, 8);
		}

		@Override
		public long extract(AEKey what, long amount, Actionable mode, IActionSource source) {
			return given.equals(what) ? amount : 0;
		}

		@Override
		public Component getDescription() {
			return Component.literal("one kind");
		}
	}

	/** Energy Cells stack. Charging a stack costs what the whole stack gains. */
	static void pylonStackOfCells(GameTestHelper helper) {
		RingRig rig = RingRig.build(helper);
		helper.setBlock(PYLON, PylonContent.block.get());
		helper.startSequence().thenIdle(RingRig.BOOT_TICKS).thenExecute(() -> {
			Player player = rig.wearer(ItemStack.EMPTY);
			ItemStack cells = AEBlocks.ENERGY_CELL.stack(16);
			player.getInventory().setItem(5, cells);
			double paid = helper.getBlockEntity(PYLON, ChargingPylonBlockEntity.class).charge(List.of(player), 10);
			double gained = cells.getOrDefault(AEComponents.STORED_ENERGY, 0.0) * cells.getCount();
			check(helper, gained > 0, "the cells were not charged");
			check(helper, Math.abs(paid - gained) < 1, "paid " + paid + " AE for " + gained + " AE");
		}).thenSucceed();
	}

	/** AE2 can drop an Energy Cell that is asked for less than a millionth of an AE, and the network goes dark. */
	static void lastBitOfCharge(GameTestHelper helper) {
		RingRig rig = RingRig.build(helper);
		helper.setBlock(RingRig.CELL, AEBlocks.ENERGY_CELL.block());
		helper.setBlock(PYLON, PylonContent.block.get());
		helper.getBlockEntity(RingRig.CELL, EnergyCellBlockEntity.class).injectAEPower(100_000, Actionable.MODULATE);
		helper.startSequence().thenIdle(RingRig.BOOT_TICKS).thenExecute(() -> {
			check(helper, GridEnergy.has(rig.grid().getEnergyService(), 100), "the network has no power to begin with");
			ItemStack ring = rig.ring(card(RingCard.RECHARGE));
			ring.set(AEComponents.STORED_ENERGY, ((MeRingItem) ring.getItem()).getAEMaxPower(ring) - 5e-7);
			Player player = rig.wearer(ring);
			Recharge.charge(RingNetwork.connect(player), RingContent.settings.get());
			check(helper, GridEnergy.has(rig.grid().getEnergyService(), 100), "the ring cost the network its cell");
			player.getInventory().setItem(5, ring.copy());
			helper.getBlockEntity(PYLON, ChargingPylonBlockEntity.class).charge(List.of(player), 10);
			check(helper, GridEnergy.has(rig.grid().getEnergyService(), 100), "the pylon cost the network its cell");
			RingService.forget(player);
		}).thenSucceed();
	}

	private BreakRingTests() {
	}
}
