package com.fiw.synapse.neoforge.gametest;

import static com.fiw.synapse.neoforge.gametest.StockKeeperTests.check;

import java.util.UUID;

import com.fiw.synapse.neoforge.ring.RingAttachments;
import com.fiw.synapse.ring.MeRingItem;
import com.fiw.synapse.ring.RingCard;
import com.fiw.synapse.ring.RingContent;
import com.fiw.synapse.ring.RingService;
import com.fiw.synapse.ring.RingStatus;
import com.fiw.synapse.ring.RingStatusPayload;
import com.mojang.authlib.GameProfile;

import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

import net.neoforged.neoforge.common.util.FakePlayer;

import appeng.api.features.GridLinkables;

/**
 * Hardening round 24: ME Ring unpowered refresh, linkTarget sync for Curios-worn rings, and
 * keepInventory respawn totem cooldown resync.
 */
final class HardeningRound24RingMenuTests {
	private HardeningRound24RingMenuTests() {
	}

	/**
	 * RingService.refresh() on a 0 AE ring in WAP range must report NO_POWER (and null network),
	 * matching RingService.update(), and must include linkTarget for Curios-worn rings.
	 */
	static void ringRefreshUnpoweredAndLinkTarget(GameTestHelper helper) {
		RingRig rig = RingRig.build(helper);
		ServerLevel level = helper.getLevel();
		GlobalPos apTarget = GlobalPos.of(level.dimension(), helper.absolutePos(RingRig.ACCESS_POINT));

		helper.startSequence()
				.thenIdle(RingRig.BOOT_TICKS)
				.thenExecute(() -> {
					ItemStack emptyRing = new ItemStack(RingContent.ring.get());
					GridLinkables.get(emptyRing.getItem()).link(emptyRing, apTarget);
					MeRingItem.cards(emptyRing).addItems(new ItemStack(RingRig.card(RingCard.HUD)));
					Player unpowered = rig.wearer(emptyRing);
					RingStatusPayload emptyPayload = RingService.refresh(unpowered);
					check(helper, emptyPayload.status() == RingStatus.NO_POWER,
							"RingService.refresh on 0 AE ring reported " + emptyPayload.status()
									+ " instead of NO_POWER");
					check(helper, emptyPayload.network() == null,
							"RingService.refresh on 0 AE ring sent non-null NetworkView");
					check(helper, apTarget.equals(emptyPayload.linkTarget()),
							"RingStatusPayload omitted linkTarget: " + emptyPayload.linkTarget());

					Player charged = rig.wearer(rig.ring(RingRig.card(RingCard.HUD)));
					RingStatusPayload onlinePayload = RingService.refresh(charged);
					check(helper, onlinePayload.status() == RingStatus.ONLINE && onlinePayload.network() != null,
							"charged ring did not refresh ONLINE");
					check(helper, apTarget.equals(onlinePayload.linkTarget()),
							"online RingStatusPayload omitted linkTarget: " + onlinePayload.linkTarget());
					RingService.forget(unpowered);
					RingService.forget(charged);
				})
				.thenSucceed();
	}

	/**
	 * After a keepInventory respawn (new ServerPlayer entity with the same UUID while RingService
	 * still tracks session.worn == true), RingService.update() must re-apply the Totem Backup
	 * visual item cooldown sweep on the new entity.
	 */
	static void totemCooldownResyncOnRespawn(GameTestHelper helper) {
		RingRig rig = RingRig.build(helper);
		ServerLevel level = helper.getLevel();
		BlockPos standPos = helper.absolutePos(new BlockPos(3, 1, 3));

		helper.startSequence()
				.thenIdle(RingRig.BOOT_TICKS)
				.thenExecute(() -> {
					UUID uuid = UUID.randomUUID();
					GameProfile profile = new GameProfile(uuid, "TotemRespawner");
					FakePlayer beforeDeath = new FakePlayer(level, profile);
					beforeDeath.setPos(Vec3.atBottomCenterOf(standPos));
					ItemStack chargedRing = rig.ring(RingRig.card(RingCard.TOTEM_BACKUP));
					RingContent.slot.set(beforeDeath, chargedRing);
					RingService.update(beforeDeath);

					long readyAt = level.getGameTime() + 4000L;
					beforeDeath.setData(RingAttachments.TOTEM_READY, readyAt);

					// Simulate keepInventory respawn: new ServerPlayer entity with same UUID,
					// ring slot & TOTEM_READY copied on death, default fresh LOOK attachment & empty cooldowns.
					FakePlayer respawned = new FakePlayer(level, profile);
					respawned.setPos(Vec3.atBottomCenterOf(standPos));
					RingContent.slot.set(respawned, chargedRing.copy());
					respawned.setData(RingAttachments.TOTEM_READY, readyAt);
					RingService.update(respawned);

					ItemStack totemCard = new ItemStack(RingRig.card(RingCard.TOTEM_BACKUP));
					check(helper, respawned.getCooldowns().isOnCooldown(totemCard.getItem()),
							"Totem Backup visual cooldown was not re-synced after keepInventory respawn");
					RingService.forget(respawned);
				})
				.thenSucceed();
	}
}
