package com.fiw.synapse.neoforge.gametest;

import static com.fiw.synapse.neoforge.gametest.RingRig.BOOT_TICKS;
import static com.fiw.synapse.neoforge.gametest.RingRig.energy;
import static com.fiw.synapse.neoforge.gametest.RingRig.worn;
import static com.fiw.synapse.neoforge.gametest.StockKeeperTests.check;

import java.util.List;

import com.fiw.synapse.community.CommunityContent;
import com.fiw.synapse.community.CommunityTerminalMenu;
import com.fiw.synapse.community.CommunityTerminalPart;
import com.fiw.synapse.pylon.ChargingPylonBlockEntity;
import com.fiw.synapse.pylon.PylonContent;
import com.fiw.synapse.ring.MeRingItem;
import com.fiw.synapse.ring.RingActionPayload;
import com.fiw.synapse.ring.RingActionPayload.Action;
import com.fiw.synapse.ring.RingCard;
import com.fiw.synapse.ring.RingContent;
import com.fiw.synapse.ring.RingLockdown;
import com.fiw.synapse.ring.RingNetwork;
import com.fiw.synapse.ring.RingReadout;
import com.fiw.synapse.ring.RingSupply;
import com.fiw.synapse.ring.Rings;
import com.fiw.synapse.ring.TeamMarks;
import com.fiw.synapse.ring.Waypoint;
import com.fiw.synapse.security.MenuGuard;
import com.fiw.synapse.security.SecurityContent;
import com.fiw.synapse.security.SecurityStationBlockEntity;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;

import net.neoforged.fml.ModList;

import appeng.api.config.Actionable;
import appeng.api.parts.IPartItem;
import appeng.api.parts.PartHelper;
import appeng.api.util.AEColor;
import appeng.core.definitions.AEBlocks;
import appeng.core.definitions.AEItems;
import appeng.core.definitions.AEParts;
import appeng.items.tools.powered.WirelessTerminalItem;
import appeng.menu.me.common.MEStorageMenu;
import appeng.parts.reporting.ItemTerminalPart;

/** Game tests of waypoints, team marks and the Charging Pylon. */
final class RingExtraTests {
	private static final BlockPos PYLON = new BlockPos(0, 1, 1);

	private RingExtraTests() {
	}

	/** Waypoints are saved on the ring and removed by index; an empty name or a 17th is refused. */
	static void waypoints(GameTestHelper helper) {
		RingRig rig = RingRig.build(helper);
		Player player = rig.wearer(rig.ring());
		new RingActionPayload(Action.ADD_WAYPOINT, 0, "   ").apply(player);
		check(helper, MeRingItem.waypoints(worn(player)).isEmpty(), "a blank name was saved");
		for (int i = 0; i < Waypoint.MAX + 1; i++) {
			new RingActionPayload(Action.ADD_WAYPOINT, 0, "Base " + i).apply(player);
		}
		var saved = MeRingItem.waypoints(worn(player));
		check(helper, saved.size() == Waypoint.MAX, "saved " + saved.size());
		check(helper, saved.getFirst().pos().pos().equals(player.blockPosition()), "wrong position");
		new RingActionPayload(Action.REMOVE_WAYPOINT, 0, "Base 0").apply(player);
		new RingActionPayload(Action.REMOVE_WAYPOINT, 99, "").apply(player);
		saved = MeRingItem.waypoints(worn(player));
		check(helper, saved.size() == Waypoint.MAX - 1 && saved.getFirst().name().equals("Base 1"), "removed wrong");
		helper.succeed();
	}

	/** A mark key places a mark on the network; pressing it again on the same spot removes it. */
	static void teamMarks(GameTestHelper helper) {
		RingRig rig = RingRig.build(helper);
		helper.startSequence().thenIdle(BOOT_TICKS).thenExecute(() -> {
			Player player = rig.wearer(rig.ring());
			long now = helper.getLevel().getGameTime();
			RingActionPayload.of(Action.MARK).apply(player);
			var marks = TeamMarks.of(rig.grid(), helper.getLevel().getServer(), now);
			check(helper, marks.size() == 1 && marks.getFirst().ownerName().equals(player.getName().getString()),
					"marks " + marks);
			RingActionPayload.of(Action.MARK).apply(player);
			check(helper, TeamMarks.of(rig.grid(), helper.getLevel().getServer(), now).isEmpty(), "the mark was not removed");

			// Out of range there is no network to mark on.
			player.setPos(player.getX() + 40, player.getY(), player.getZ());
			check(helper, RingNetwork.connect(player) == null, "connected out of range");
			RingActionPayload.of(Action.MARK).apply(player);
			check(helper, TeamMarks.of(rig.grid(), helper.getLevel().getServer(), now).isEmpty(), "marked out of range");
		}).thenSucceed();
	}

	/** The pylon charges a carried terminal and the worn ring; a player out of range gets nothing. */
	static void pylon(GameTestHelper helper) {
		RingRig rig = RingRig.build(helper);
		helper.setBlock(PYLON, PylonContent.block.get());
		helper.startSequence().thenIdle(BOOT_TICKS).thenExecute(() -> {
			ItemStack ring = rig.ring();
			((MeRingItem) ring.getItem()).extractAEPower(ring, Double.MAX_VALUE, Actionable.MODULATE);
			Player near = helper.makeMockPlayer(GameType.SURVIVAL);
			Player far = helper.makeMockPlayer(GameType.SURVIVAL);
			BlockPos at = helper.absolutePos(PYLON);
			near.setPos(at.getX() + 2.5, at.getY(), at.getZ() + 0.5);
			far.setPos(at.getX() + 30.5, at.getY(), at.getZ() + 0.5);
			RingContent.slot.set(near, ring);
			RingContent.slot.set(far, ring.copy());
			ItemStack terminal = AEItems.WIRELESS_TERMINAL.stack();
			near.getInventory().setItem(5, terminal);
			var pylon = ChargingPylonBlockEntity.class.cast(helper.getBlockEntity(PYLON));
			check(helper, pylon.node().isActive(), "the pylon is not active");
			check(helper, pylon.charge(List.of(near, far), 10) > 0, "the pylon moved no energy");
			WirelessTerminalItem item = (WirelessTerminalItem) terminal.getItem();
			check(helper, item.getAECurrentPower(near.getInventory().getItem(5)) > 0, "the terminal is empty");
			check(helper, energy(worn(near)) > 0, "the worn ring is empty");
			check(helper, energy(worn(far)) == 0, "charged out of range");
		}).thenSucceed();
	}

	/**
	 * With Curios loaded (-Pcurios=true), a ring in its ring slot works and keeps changes.
	 * Without it there is nothing to test, and nothing but the own slot may be searched.
	 */
	static void curiosSlot(GameTestHelper helper) {
		boolean curios = ModList.get().isLoaded("curios");
		check(helper, RingContent.wornItems.size() == (curios ? 2 : 1), "wrong places searched for a ring");
		if (!curios) {
			helper.succeed();
			return;
		}
		RingRig rig = RingRig.build(helper);
		helper.startSequence().thenIdle(BOOT_TICKS).thenExecute(() -> {
			Player player = rig.wearer(ItemStack.EMPTY);
			check(helper, Rings.worn(player) == null, "a ring found on an empty player");
			ItemStack ring = rig.ring();
			int inserted;
			try {
				inserted = CuriosAccess.insert(player, ring);
			} catch (ReflectiveOperationException e) {
				throw new IllegalStateException("Curios API changed", e);
			}
			check(helper, inserted == 1, "Curios took " + inserted + " rings");
			var worn = Rings.worn(player);
			check(helper, worn != null, "the Curios ring was not found");
			MeRingItem.use(worn.stack(), 1000);
			worn.save();
			worn.save();
			double after = energy(Rings.worn(player).stack());
			check(helper, Math.abs(after - (energy(ring) - 1000)) < 1e-6, "energy not saved: " + after);
		}).thenSucceed();
	}

	/**
	 * Remote lockdown from the owner's ring locks normal and community terminals for trusted
	 * players and strangers alike; a trusted player cannot toggle it and lifting restores access.
	 */
	static void remoteLockdown(GameTestHelper helper) {
		RingRig rig = RingRig.build(helper);
		BlockPos cablePos = new BlockPos(2, 2, 1);
		BlockPos stationPos = new BlockPos(0, 1, 1);
		ServerPlayer owner = SecurityNetwork.player(helper, "LockOwner");
		ServerPlayer friend = SecurityNetwork.player(helper, "LockFriend");
		ServerPlayer stranger = SecurityNetwork.player(helper, "LockStranger");
		BlockPos at = helper.absolutePos(new BlockPos(3, 1, 3));
		owner.setPos(at.getX() + 0.5, at.getY(), at.getZ() + 0.5);
		friend.setPos(at.getX() + 0.5, at.getY(), at.getZ() + 0.5);
		PartHelper.setPart(helper.getLevel(), helper.absolutePos(cablePos), null, owner,
				AEParts.GLASS_CABLE.item(AEColor.TRANSPARENT));
		ItemTerminalPart terminal = PartHelper.setPart(helper.getLevel(), helper.absolutePos(cablePos), Direction.NORTH,
				owner, AEParts.TERMINAL.get());
		@SuppressWarnings("unchecked")
		CommunityTerminalPart community = PartHelper.setPart(helper.getLevel(), helper.absolutePos(cablePos),
				Direction.SOUTH, owner, (IPartItem<CommunityTerminalPart>) CommunityContent.item.get());

		helper.startSequence().thenIdle(BOOT_TICKS).thenExecute(() -> {
			RingContent.slot.set(owner, rig.ring());
			RingContent.slot.set(friend, rig.ring());
			// Negative case 1: without a Security Station, lockdown does nothing safely.
			RingLockdown.toggle(owner);

			helper.setBlock(stationPos, SecurityContent.block.get());
			SecurityStationBlockEntity station = SecurityStationBlockEntity.class.cast(helper.getBlockEntity(stationPos));
			station.placedBy(owner);
			station.addTrusted(friend.getUUID(), friend.getGameProfile().getName());
		}).thenIdle(BOOT_TICKS).thenExecute(() -> {
			SecurityStationBlockEntity station = SecurityStationBlockEntity.class.cast(helper.getBlockEntity(stationPos));
			MEStorageMenu friendNormal = new MEStorageMenu(MEStorageMenu.TYPE, 1, friend.getInventory(), terminal);
			MEStorageMenu strangerCommunity = new CommunityTerminalMenu(CommunityContent.menu.get(), 1,
					stranger.getInventory(), community);
			MEStorageMenu ownerNormal = new MEStorageMenu(MEStorageMenu.TYPE, 2, owner.getInventory(), terminal);
			check(helper, MenuGuard.mayOpen(friend, friendNormal), "trusted player denied before lockdown");
			check(helper, MenuGuard.mayOpen(stranger, strangerCommunity), "stranger denied community before lockdown");

			// Negative case 2: a trusted player cannot toggle lockdown.
			RingLockdown.toggle(friend);
			check(helper, !station.isLockdown(), "trusted player toggled lockdown");

			// Owner enables remote lockdown via the ring payload.
			RingActionPayload.of(Action.LOCKDOWN).apply(owner);
			check(helper, station.isLockdown(), "owner failed to enable lockdown");
			check(helper, !MenuGuard.mayOpen(friend, friendNormal), "trusted player allowed during lockdown");
			check(helper, !MenuGuard.mayOpen(stranger, strangerCommunity), "community terminal open during lockdown");
			check(helper, MenuGuard.mayOpen(owner, ownerNormal), "owner locked out during lockdown");

			// Owner lifts lockdown via the ring payload; access returns.
			RingActionPayload.of(Action.LOCKDOWN).apply(owner);
			check(helper, !station.isLockdown(), "owner failed to lift lockdown");
			check(helper, MenuGuard.mayOpen(friend, friendNormal), "trusted player still denied after unlock");
			check(helper, MenuGuard.mayOpen(stranger, strangerCommunity), "community terminal still denied after unlock");
		}).thenSucceed();
	}

	/** The ME HUD readout reports 0 problems on a healthy network and >0 when a device lacks a channel. */
	static void hudProblemCount(GameTestHelper helper) {
		RingRig rig = RingRig.build(helper);
		helper.setBlock(new BlockPos(1, 1, 2), AEBlocks.CONTROLLER.block());
		helper.startSequence().thenIdle(BOOT_TICKS).thenExecute(() -> {
			ItemStack ring = rig.ring(RingRig.card(RingCard.HUD));
			Player player = rig.wearer(ring);
			RingNetwork network = RingNetwork.connect(player);
			check(helper, network != null, "ring offline");
			var healthy = RingReadout.network(player, ring, network.grid(), RingSupply.scan(network, false));
			check(helper, healthy.problems() == 0, "expected 0 problems, got " + healthy.problems());

			// 9 interfaces behind one glass cable off the controller overflow its 8 channels.
			BlockPos cableStart = new BlockPos(1, 1, 3);
			PartHelper.setPart(helper.getLevel(), helper.absolutePos(cableStart), null, player,
					AEParts.GLASS_CABLE.item(AEColor.TRANSPARENT));
			for (int i = 0; i < 9; i++) {
				helper.setBlock(new BlockPos(1 + i % 3, 1, 4 + i / 3), AEBlocks.INTERFACE.block());
			}
		}).thenIdle(60).thenExecute(() -> {
			ItemStack ring = rig.ring(RingRig.card(RingCard.HUD));
			Player player = rig.wearer(ring);
			RingNetwork network = RingNetwork.connect(player);
			check(helper, network != null, "ring offline after adding interfaces");
			var broken = RingReadout.network(player, ring, network.grid(), RingSupply.scan(network, false));
			check(helper, broken.problems() > 0, "expected channel problems on HUD, got 0");
		}).thenSucceed();
	}
}
