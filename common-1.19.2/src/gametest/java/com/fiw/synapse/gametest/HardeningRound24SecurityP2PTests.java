package com.fiw.synapse.gametest;

import static com.fiw.synapse.gametest.StockKeeperTests.check;

import java.util.OptionalInt;
import java.util.UUID;

import com.fiw.synapse.core.filter.Rule;
import com.fiw.synapse.core.filter.RuleFilter;
import com.fiw.synapse.core.filter.RuleKind;
import com.fiw.synapse.filter.KeyRuleFilter;
import com.fiw.synapse.grid.GridLink;
import com.fiw.synapse.p2p.P2PContent;
import com.fiw.synapse.p2p.P2PManagerCardItem;
import com.fiw.synapse.p2p.P2PManagerMenu;
import com.fiw.synapse.security.NetworkGuard;
import com.fiw.synapse.security.SecurityContent;
import com.fiw.synapse.security.SecurityStationBlockEntity;
import com.mojang.authlib.GameProfile;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

import appeng.api.parts.PartHelper;
import appeng.api.stacks.AEItemKey;
import appeng.api.util.AEColor;
import appeng.core.definitions.AEBlocks;
import appeng.core.definitions.AEParts;
import appeng.util.Platform;

/**
 * Hardening round 24: Security Station placed by a machine (FakePlayer / Formation Plane),
 * P2P Manager Card right-click on non-network blocks when bound, and Rule Filter component
 * checks when a default component was explicitly removed.
 */
final class HardeningRound24SecurityP2PTests {
	private HardeningRound24SecurityP2PTests() {
	}

	/** Captures menus and titles opened through Player.openMenu on FakePlayer. */
	static final class MenuSpyPlayer extends TestPlayer {
		Component lastTitle;
		AbstractContainerMenu lastMenu;
		Component lastMessage;

		MenuSpyPlayer(ServerLevel level, String name) {
			super(level, new GameProfile(UUID.randomUUID(), name));
		}

		@Override
		public OptionalInt openMenu(MenuProvider provider) {
			return capture(provider);
		}

		private OptionalInt capture(MenuProvider provider) {
			lastTitle = provider.getDisplayName();
			lastMenu = provider.createMenu(1, getInventory(), this);
			containerMenu = lastMenu;
			return OptionalInt.of(1);
		}

		@Override
		public void sendSystemMessage(Component message) {
			lastMessage = message;
		}

		void clearCaptured() {
			lastMessage = null;
			lastTitle = null;
			lastMenu = null;
		}
	}

	/**
	 * DOCUMENTATION.md: "A station placed by a machine has no owner and does nothing."
	 * Machines such as AE2's Formation Plane place blocks using a FakePlayer; SecurityStationBlock
	 * must not assign a FakePlayer as owner, while a real player still becomes owner.
	 */
	static void securityStationMachinePlacerNoOwner(GameTestHelper helper) {
		var part = SecurityNetwork.build(helper, AEParts.TERMINAL.asItem());
		ServerLevel level = helper.getLevel();
		BlockPos machineStationPos = helper.absolutePos(SecurityNetwork.STATION);
		helper.setBlock(SecurityNetwork.STATION, SecurityContent.block.get());
		Player machine = Platform.getPlayer(level);
		SecurityContent.block.get().setPlacedBy(level, machineStationPos,
				level.getBlockState(machineStationPos), machine, new ItemStack(SecurityContent.block.get()));
		SecurityStationBlockEntity machineStation = SecurityStationBlockEntity.class.cast(TestCompat.at(helper, SecurityNetwork.STATION));

		BlockPos playerStationRel = new BlockPos(3, 1, 3);
		BlockPos playerStationPos = helper.absolutePos(playerStationRel);
		helper.setBlock(playerStationRel, SecurityContent.block.get());
		ServerPlayer realPlayer = TestConnections.join(helper, "Owner24", payload -> {
		});
		SecurityContent.block.get().setPlacedBy(level, playerStationPos,
				level.getBlockState(playerStationPos), realPlayer, new ItemStack(SecurityContent.block.get()));
		SecurityStationBlockEntity playerStation = SecurityStationBlockEntity.class.cast(TestCompat.at(helper, playerStationRel));

		helper.startSequence()
				.thenIdle(SecurityNetwork.BOOT_TICKS)
				.thenExecute(() -> {
					check(helper, machineStation.trust() == null,
							"machine-placed Security Station got owner: " + machineStation.trust());
					check(helper, machineStation.status() == SecurityStationBlockEntity.Status.NO_OWNER,
							"expected NO_OWNER for machine-placed station, got " + machineStation.status());
					NetworkGuard guard = NetworkGuard.of(SecurityNetwork.grid(helper, part));
					check(helper, !guard.isGuarded(),
							"network was guarded by a machine-placed Security Station");
					check(helper, playerStation.trust() != null
							&& playerStation.trust().isOwner(realPlayer.getUUID()),
							"real player placing Security Station did not become owner");
					level.getServer().getPlayerList().remove(realPlayer);
				})
				.thenSucceed();
	}

	/**
	 * DOCUMENTATION.md: once bound, right-clicking opens the P2P tunnel list (even when aimed at a
	 * non-network block like floor or wall); sneaking on a non-network block stays an attempted
	 * rebind and does not open the screen or overwrite the binding.
	 */
	static void p2pCardBoundRightClickNonNetwork(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		helper.setBlock(new BlockPos(0, 1, 1), AEBlocks.CREATIVE_ENERGY_CELL.block());
		BlockPos cablePos = helper.absolutePos(new BlockPos(1, 1, 1));
		PartHelper.setPart(level, cablePos, null, null, AEParts.GLASS_CABLE.item(AEColor.TRANSPARENT));
		BlockPos stoneRel = new BlockPos(2, 1, 1);
		BlockPos stonePos = helper.absolutePos(stoneRel);
		helper.setBlock(stoneRel, Blocks.STONE);

		MenuSpyPlayer player = new MenuSpyPlayer(level, "P2PClicker");
		player.setPos(Vec3.atCenterOf(stonePos).add(0, 1, 0));

		helper.startSequence()
				.thenIdle(SecurityNetwork.BOOT_TICKS)
				.thenExecute(() -> {
					ItemStack card = new ItemStack(P2PContent.managerCard.get());
					GridLink link = new GridLink(level.dimension(), cablePos);
					P2PManagerCardItem.setBinding(card, link);
					player.getInventory().selected = 0;
					player.getInventory().setItem(0, card);

					// Normal right-click on stone with a bound card opens the bound P2P tunnel list.
					player.setShiftKeyDown(false);
					player.clearCaptured();
					card.getItem().useOn(new UseOnContext(player, InteractionHand.MAIN_HAND,
							new BlockHitResult(Vec3.atCenterOf(stonePos), Direction.UP, stonePos, false)));
					check(helper, player.lastMenu instanceof P2PManagerMenu,
							"bound P2P card right-clicked on stone did not open P2PManagerMenu: " + player.lastMenu);
					check(helper, link.equals(P2PManagerCardItem.binding(card)),
							"binding changed on non-network block");

					// Sneak-right-click on stone tries to rebind, so it refuses and does not open.
					player.setShiftKeyDown(true);
					player.clearCaptured();
					card.getItem().useOn(new UseOnContext(player, InteractionHand.MAIN_HAND,
							new BlockHitResult(Vec3.atCenterOf(stonePos), Direction.UP, stonePos, false)));
					check(helper, player.lastMenu == null,
							"sneak-right-click on stone unexpectedly opened P2PManagerMenu");
					check(helper, link.equals(P2PManagerCardItem.binding(card)),
							"failed rebind overwrote existing binding");

					// Unbound card on stone does not open.
					ItemStack unbound = new ItemStack(P2PContent.managerCard.get());
					player.getInventory().setItem(0, unbound);
					player.setShiftKeyDown(false);
					player.clearCaptured();
					unbound.getItem().useOn(new UseOnContext(player, InteractionHand.MAIN_HAND,
							new BlockHitResult(Vec3.atCenterOf(stonePos), Direction.UP, stonePos, false)));
					check(helper, player.lastMenu == null, "unbound card on stone opened menu");
				})
				.thenSucceed();
	}

	/**
	 * A Rule Filter COMPONENT rule naming a specific data component must not match an item stack
	 * where that default component was explicitly removed (DataComponentPatch stores Optional.empty()).
	 */
	static void ruleFilterRemovedDefaultComponent(GameTestHelper helper) {
		ItemStack stripped = new ItemStack(Items.DIAMOND_SWORD);
		stripped.setDamageValue(5);
		stripped.removeTagKey("Damage");
		KeyRuleFilter maxDamageFilter = new KeyRuleFilter(
				new RuleFilter(java.util.List.of(Rule.of(RuleKind.COMPONENT, "minecraft:damage", true)), false));
		check(helper, !maxDamageFilter.allows(AEItemKey.of(stripped)),
				"COMPONENT rule matched an item whose minecraft:damage component was removed");

		ItemStack renamed = new ItemStack(Items.IRON_INGOT);
		TestCompat.name(renamed, Component.literal("Marked"));
		KeyRuleFilter nameFilter = new KeyRuleFilter(
				new RuleFilter(java.util.List.of(Rule.of(RuleKind.COMPONENT, "minecraft:custom_name", true)), false));
		check(helper, nameFilter.allows(AEItemKey.of(renamed)),
				"COMPONENT rule did not match an item with minecraft:custom_name set");
		check(helper, !nameFilter.allows(AEItemKey.of(Items.IRON_INGOT)),
				"COMPONENT rule matched plain iron ingot without custom_name");
		ItemStack head = new ItemStack(Items.PLAYER_HEAD);
		head.getOrCreateTag().putString("SkullOwner", "Dev");
		KeyRuleFilter ownerRule = new KeyRuleFilter(
				new RuleFilter(java.util.List.of(Rule.of(RuleKind.COMPONENT, "SkullOwner", true)), false));
		check(helper, ownerRule.allows(AEItemKey.of(head)), "COMPONENT rule did not match a head with SkullOwner");
		helper.succeed();
	}
}
