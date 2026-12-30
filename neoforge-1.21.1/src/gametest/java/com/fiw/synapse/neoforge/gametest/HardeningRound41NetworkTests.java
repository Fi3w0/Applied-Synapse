package com.fiw.synapse.neoforge.gametest;

import static com.fiw.synapse.neoforge.gametest.StockKeeperTests.check;

import java.util.List;

import com.fiw.synapse.admin.FeatureToggleManager;
import com.fiw.synapse.community.CommunityContent;
import com.fiw.synapse.community.CommunityTerminalPart;
import com.fiw.synapse.crafting.queue.CraftingQueueBlockEntity;
import com.fiw.synapse.grid.GridLink;
import com.fiw.synapse.p2p.P2PContent;
import com.fiw.synapse.p2p.P2PManagerCardItem;
import com.fiw.synapse.p2p.P2PManagerMenu;
import com.fiw.synapse.pylon.ChargingPylonBlockEntity;
import com.fiw.synapse.pylon.PylonContent;
import com.fiw.synapse.ring.MeRingItem;
import com.fiw.synapse.ring.RingActionPayload;
import com.fiw.synapse.ring.RingActionPayload.Action;
import com.fiw.synapse.ring.RingCard;
import com.fiw.synapse.ring.RingContent;
import com.fiw.synapse.ring.RingService;
import com.fiw.synapse.scanner.ScannerContent;
import com.fiw.synapse.scanner.ScannerRun;
import com.fiw.synapse.security.SecurityStationBlockEntity;
import com.fiw.synapse.terminal.EmitterTerminalMenu;
import com.fiw.synapse.terminal.EmitterTerminalPart;
import com.fiw.synapse.terminal.TerminalContent;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

import appeng.api.config.Actionable;
import appeng.api.networking.security.IActionSource;
import appeng.api.parts.IPart;
import appeng.api.parts.IPartItem;
import appeng.api.stacks.AEItemKey;
import appeng.core.definitions.AEParts;

/** Hardening round 41: admin switches of the ring's cards, the network blocks and the terminals. */
final class HardeningRound41NetworkTests {
	private static final AEItemKey COBBLE = AEItemKey.of(Items.COBBLESTONE);
	private static final AEItemKey STONE = AEItemKey.of(Items.STONE);

	private HardeningRound41NetworkTests() {
	}

	/** Each supply card, switched off, leaves its things on the network; on, it brings them. */
	static void ringSupplyCards(GameTestHelper helper) {
		RingRig rig = RingRig.build(helper);
		helper.startSequence().thenIdle(RingRig.BOOT_TICKS).thenExecute(() -> {
			rig.insert(Items.BREAD, 3);
			rig.insert(Items.ARROW, 5);
			rig.insert(Items.TOTEM_OF_UNDYING, 1);
			rig.insert(Items.FIREWORK_ROCKET, 64);
		}).thenIdle(3).thenExecute(() -> {
			Player player = rig.wearer(rig.ring(RingRig.card(RingCard.AUTO_FEED), RingRig.card(RingCard.ARROW_SUPPLY),
					RingRig.card(RingCard.TOTEM_BACKUP), RingRig.card(RingCard.ROCKET_SUPPLY)));
			ItemStack bow = new ItemStack(Items.BOW);
			player.setItemInHand(InteractionHand.MAIN_HAND, bow);
			player.getFoodData().setFoodLevel(6);
			SwitchedOff.during("auto_feed_card", () -> RingService.update(player));
			check(helper, player.getFoodData().getFoodLevel() == 6, "fed without the card");
			SwitchedOff.during("arrow_supply_card",
					() -> check(helper, player.getProjectile(bow).isEmpty(), "an arrow without the card"));
			SwitchedOff.during("totem_backup_card", () -> totem(player));
			check(helper, player.getOffhandItem().isEmpty(), "a totem without the card");
			player.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.ELYTRA));
			player.startFallFlying();
			SwitchedOff.during("rocket_supply_card", () -> RingService.update(player));
			check(helper, player.getOffhandItem().isEmpty(), "rockets without the card");

			player.stopFallFlying();
			player.getFoodData().setFoodLevel(6);
			RingService.update(player);
			check(helper, player.getFoodData().getFoodLevel() > 6, "Auto-feed did not come back");
			check(helper, player.getProjectile(bow).is(Items.ARROW), "Arrow supply did not come back");
			totem(player);
			check(helper, player.getOffhandItem().is(Items.TOTEM_OF_UNDYING), "Totem backup did not come back");
			player.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
			player.startFallFlying();
			RingService.update(player);
			check(helper, player.getOffhandItem().is(Items.FIREWORK_ROCKET), "Rocket supply did not come back");
		}).thenSucceed();
	}

	private static void totem(Player player) {
		RingService.totemUsed(player, InteractionHand.OFF_HAND);
		RingService.tick(player);
	}

	/** Quick deposit, Recharge, ME HUD and the energy cards; a Dense Energy Card keeps the battery it gave. */
	static void ringOtherCards(GameTestHelper helper) {
		RingRig rig = RingRig.build(helper);
		helper.startSequence().thenIdle(RingRig.BOOT_TICKS).thenExecute(() -> {
			Player player = rig.wearer(rig.ring(RingRig.card(RingCard.QUICK_DEPOSIT), RingRig.card(RingCard.RECHARGE),
					RingRig.card(RingCard.HUD), RingContent.denseEnergyCard.get()));
			player.getInventory().setItem(20, new ItemStack(Items.COBBLESTONE, 30));
			SwitchedOff.during("quick_deposit_card", () -> RingActionPayload.of(Action.QUICK_DEPOSIT).apply(player));
			check(helper, rig.stored(COBBLE) == 0, "deposited without the card");
			RingActionPayload.of(Action.QUICK_DEPOSIT).apply(player);
			check(helper, rig.stored(COBBLE) == 30, "Quick deposit did not come back");

			SwitchedOff.during("hud_card",
					() -> check(helper, RingService.refresh(player).network() == null, "numbers without the card"));
			check(helper, RingService.refresh(player).network() != null, "ME HUD did not come back");

			MeRingItem item = (MeRingItem) RingContent.ring.get();
			ItemStack ring = RingRig.worn(player);
			item.extractAEPower(ring, item.getAECurrentPower(ring) / 2, Actionable.MODULATE);
			RingContent.slot.set(player, ring);
			double half = RingRig.energy(RingRig.worn(player));
			SwitchedOff.during("recharge_card", () -> RingService.update(player));
			check(helper, RingRig.energy(RingRig.worn(player)) < half, "charged without the card");
			double before = RingRig.energy(RingRig.worn(player));
			RingService.update(player);
			check(helper, RingRig.energy(RingRig.worn(player)) > before, "Recharge did not come back");

			double battery = item.getAEMaxPower(RingRig.worn(player));
			check(helper, battery == 9 * RingContent.settings.get().battery(), "battery " + battery);
			SwitchedOff.during("dense_energy_card", () -> check(helper,
					item.getAEMaxPower(RingRig.worn(player)) == battery, "the battery shrank with its energy in it"));
			ItemStack creative = rig.ring(RingContent.creativeEnergyCard.get());
			check(helper, MeRingItem.creative(creative), "the Creative Energy Card does nothing");
			SwitchedOff.during("creative_energy_card",
					() -> check(helper, !MeRingItem.creative(creative), "infinite energy without the card"));
		}).thenSucceed();
	}

	/** The queue keeps its job while off and starts it when on again. Runs alone: off for several ticks. */
	static void queueSwitch(GameTestHelper helper) {
		CraftingQueueBlockEntity queue = CraftingQueueTests.buildNetwork(helper);
		String off = "me_crafting_queue";
		helper.startSequence().thenIdle(60).thenExecute(() -> {
			CraftingQueueTests.activeGrid(helper, queue).getStorageService().getInventory().insert(COBBLE, 32,
					Actionable.MODULATE, IActionSource.empty());
			FeatureToggleManager.setEnabled(off, false);
			check(helper, queue.enqueue(STONE, 1), "the job was refused");
		}).thenIdle(60).thenExecute(() -> {
			FeatureToggleManager.setEnabled(off, true);
			check(helper, queue.queue().size() == 1 && queue.cpus().busy() == 0, "started the job while off");
		}).thenWaitUntil(() -> check(helper, queue.queue().isEmpty() && queue.cpus().busy() == 1,
				"the waiting job did not start")).thenSucceed();
	}

	/** The pylon charges nobody while off. */
	static void pylonSwitch(GameTestHelper helper) {
		RingRig rig = RingRig.build(helper);
		BlockPos at = new BlockPos(0, 1, 1);
		helper.setBlock(at, PylonContent.block.get());
		helper.startSequence().thenIdle(RingRig.BOOT_TICKS).thenExecute(() -> {
			ItemStack ring = rig.ring();
			((MeRingItem) ring.getItem()).extractAEPower(ring, Double.MAX_VALUE, Actionable.MODULATE);
			Player player = rig.wearer(ring);
			var pylon = ChargingPylonBlockEntity.class.cast(helper.getBlockEntity(at));
			SwitchedOff.during("charging_pylon",
					() -> check(helper, pylon.charge(List.of(player), 10) == 0, "charged while off"));
			check(helper, pylon.charge(List.of(player), 10) > 0, "does not charge when on");
		}).thenSucceed();
	}

	/** Open Emitter and Community Terminals and the P2P Manager Card close, and the scanner stops scanning. */
	@SuppressWarnings("unchecked")
	static void terminalAndToolSwitches(GameTestHelper helper) {
		CommunityTerminalPart community = SecurityNetwork.build(helper,
				(IPartItem<CommunityTerminalPart>) CommunityContent.item.get());
		BlockPos cable = helper.absolutePos(SecurityNetwork.CABLE);
		EmitterTerminalPart emitters = appeng.api.parts.PartHelper.setPart(helper.getLevel(), cable,
				net.minecraft.core.Direction.SOUTH, null,
				(IPartItem<EmitterTerminalPart>) TerminalContent.emitterTerminal.get());
		ServerPlayer player = SecurityNetwork.player(helper, "Reader");
		helper.startSequence().thenIdle(SecurityNetwork.BOOT_TICKS).thenExecute(() -> {
			player.setPos(Vec3.atCenterOf(cable).add(0, 1, 0));
			var communityMenu = new CommunityTests.TestMenu(player, community);
			var emitterMenu = new EmitterTerminalMenu(TerminalContent.emitterMenu.get(), 2, player.getInventory(), emitters);
			GridLink link = new GridLink(helper.getLevel().dimension(), cable);
			ItemStack card = new ItemStack(P2PContent.managerCard.get());
			P2PManagerCardItem.setBinding(card, link);
			player.setItemInHand(InteractionHand.MAIN_HAND, card);
			var cardMenu = new P2PManagerMenu(3, player.getInventory());
			for (var open : List.of(communityMenu, emitterMenu, cardMenu)) {
				check(helper, open.stillValid(player), open.getClass().getSimpleName() + " does not open");
			}
			SwitchedOff.during("community_terminal",
					() -> check(helper, !communityMenu.stillValid(player), "the Community Terminal stays open"));
			SwitchedOff.during("emitter_terminal",
					() -> check(helper, !emitterMenu.stillValid(player), "the Emitter Terminal stays open"));
			SwitchedOff.during("p2p_manager_card",
					() -> check(helper, !cardMenu.stillValid(player), "the P2P Manager Card stays open"));

			ItemStack scanner = new ItemStack(ScannerContent.scanner.get());
			scanner.set(ScannerContent.link.get(), link);
			player.getAbilities().instabuild = true;
			var open = new com.fiw.synapse.core.scanner.ScannerSettings(20, 64, 256, 30, 0, 100_000, 4096, false);
			SwitchedOff.during("network_scanner",
					() -> check(helper, ScannerRun.scan(player, scanner, open) == null, "scanned while off"));
			check(helper, ScannerRun.scan(player, scanner, open) != null, "does not scan when on");
		}).thenSucceed();
	}

	/** The ring cannot lock the network while remote lockdown is off. */
	static void lockdownSwitch(GameTestHelper helper) {
		RingRig rig = RingRig.build(helper);
		ServerPlayer owner = SecurityNetwork.player(helper, "Owner");
		SecurityStationBlockEntity station = SecurityNetwork.station(helper, RingRig.DRIVE.east(), owner);
		helper.startSequence().thenIdle(RingRig.BOOT_TICKS).thenExecute(() -> {
			owner.setPos(Vec3.atBottomCenterOf(helper.absolutePos(new BlockPos(3, 1, 3))));
			RingContent.slot.set(owner, rig.ring());
			SwitchedOff.during("ring_lockdown", () -> {
				RingActionPayload.of(Action.LOCKDOWN).apply(owner);
				check(helper, !station.isLockdown() && !RingService.refresh(owner).canLockdown(), "locked while off");
			});
			RingActionPayload.of(Action.LOCKDOWN).apply(owner);
			check(helper, station.isLockdown(), "does not lock when on");
		}).thenSucceed();
	}

	/**
	 * A cable a stranger placed while the Security Station was switched off is cut as soon as it guards
	 * again, not when the next device happens to join. Runs alone: the switch is off for several ticks.
	 */
	static void stationSwitchedOnAgainCutsStrangers(GameTestHelper helper) {
		IPart terminal = SecurityNetwork.build(helper, AEParts.TERMINAL.get());
		ServerPlayer owner = SecurityNetwork.player(helper, "Owner");
		ServerPlayer stranger = SecurityNetwork.player(helper, "Stranger");
		SecurityNetwork.station(helper, SecurityNetwork.STATION, owner);
		IPart[] cable = new IPart[1];
		String station = "me_security_station";
		helper.startSequence().thenIdle(SecurityNetwork.BOOT_TICKS).thenExecute(() -> {
			FeatureToggleManager.setEnabled(station, false);
			cable[0] = SecurityNetwork.cable(helper, SecurityNetwork.CABLE.above(), stranger);
		}).thenIdle(5).thenExecute(() -> {
			FeatureToggleManager.setEnabled(station, true);
			check(helper, sameNetwork(cable[0], terminal), "cut while the station was off");
		}).thenIdle(5).thenExecute(() -> check(helper, !sameNetwork(cable[0], terminal),
				"the stranger's cable is still on the guarded network")).thenSucceed();
	}

	private static boolean sameNetwork(IPart one, IPart other) {
		return one.getGridNode().getGrid() == other.getGridNode().getGrid();
	}
}
