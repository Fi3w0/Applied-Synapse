package com.fiw.synapse.neoforge.gametest;

import static com.fiw.synapse.neoforge.gametest.AutomationNetwork.check;
import static com.fiw.synapse.neoforge.gametest.SecurityNetwork.BOOT_TICKS;
import static com.fiw.synapse.neoforge.gametest.SecurityNetwork.STATION;
import static com.fiw.synapse.neoforge.gametest.SecurityNetwork.station;

import com.fiw.synapse.grid.PartTarget;
import com.fiw.synapse.card.CardContent;
import com.fiw.synapse.card.RegulatorCardItem;
import com.fiw.synapse.card.RegulatorMenu;
import com.fiw.synapse.card.RegulatorPayload;
import com.fiw.synapse.community.CommunityContent;
import com.fiw.synapse.community.CommunityTerminalPart;
import com.fiw.synapse.crafting.queue.CraftingQueueBlockEntity;
import com.fiw.synapse.filter.FilterContent;
import com.fiw.synapse.filter.RuleFilterMenu;
import com.fiw.synapse.filter.RuleFilterPayload;
import com.fiw.synapse.grid.GridLink;
import com.fiw.synapse.p2p.P2PActionPayload;
import com.fiw.synapse.p2p.P2PContent;
import com.fiw.synapse.p2p.P2PManagerCardItem;
import com.fiw.synapse.p2p.P2PManagerMenu;
import com.fiw.synapse.ring.MeRingItem;
import com.fiw.synapse.ring.RingActionPayload;
import com.fiw.synapse.ring.RingCard;
import com.fiw.synapse.ring.RingContent;
import com.fiw.synapse.ring.RingMenu;
import com.fiw.synapse.security.GuardRules;
import com.fiw.synapse.security.SecurityStationBlockEntity;
import com.fiw.synapse.security.StationMenu;
import com.fiw.synapse.security.StationPayloads;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import io.netty.handler.codec.DecoderException;

import net.minecraft.core.registries.Registries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

import net.neoforged.neoforge.common.util.FakePlayer;

import appeng.api.config.Actionable;
import appeng.api.networking.crafting.CalculationStrategy;
import appeng.api.networking.security.IActionSource;
import appeng.api.parts.IPartItem;
import appeng.api.parts.PartHelper;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.GenericStack;
import appeng.api.util.AEColor;
import appeng.core.definitions.AEBlocks;
import appeng.core.definitions.AEItems;
import appeng.core.definitions.AEParts;
import appeng.menu.locator.MenuLocators;
import appeng.menu.me.crafting.CraftConfirmMenu;
import appeng.parts.p2p.RedstoneP2PTunnelPart;

/** Hardening round 12: station security, forged packets, held-card/ring menus and Community craft race. */
final class HardeningPacketTests {
	private static final AEItemKey STONE = AEItemKey.of(Items.STONE);
	private static final AEItemKey COBBLE = AEItemKey.of(Items.COBBLESTONE);

	private HardeningPacketTests() {
	}

	/** StationMenu blocks spectators and wrong-dimension access; GuardRules blocks stranger tools on Security Station. */
	static void stationAndSecurityAccess(GameTestHelper helper) {
		SecurityNetwork.build(helper, AEParts.TERMINAL.get());
		var owner = new MenuGuardTests.Viewer(helper, "Owner");
		var stranger = new MenuGuardTests.Viewer(helper, "Stranger");
		SecurityStationBlockEntity station = station(helper, STATION, owner);
		BlockPos absStation = helper.absolutePos(STATION);

		helper.startSequence()
				.thenIdle(BOOT_TICKS)
				.thenExecute(() -> {
					var menu = owner.open((StationMenu) station.createMenu(1, owner.getInventory(), owner));
					check(helper, menu.stillValid(owner), "owner StationMenu should be valid");

					// Spectator owner cannot keep StationMenu open or toggle lockdown.
					owner.spectator = true;
					check(helper, !menu.stillValid(owner), "StationMenu stayed valid for spectator");
					new StationPayloads.SetLockdown(1, true).apply(owner);
					check(helper, !station.isLockdown(), "spectator toggled lockdown");
					owner.spectator = false;

					// Player in another dimension at the exact same coordinates cannot pass stillValid.
					ServerLevel nether = helper.getLevel().getServer().getLevel(Level.NETHER);
					if (nether != null) {
						var netherOwner = new FakePlayer(nether, owner.getGameProfile());
						netherOwner.setPos(Vec3.atCenterOf(absStation));
						check(helper, !menu.stillValid(netherOwner),
								"StationMenu stayed valid for player in another dimension at same coordinates");
					}

					// Stranger with empty hand gets through mayUse (for the not-owner chat message),
					// but stranger with a tool (P2P Manager Card or AE2 Memory Card) must be refused.
					Vec3 hit = Vec3.atCenterOf(absStation);
					check(helper, GuardRules.mayUse(stranger, helper.getLevel(), absStation, hit, ItemStack.EMPTY),
							"empty hand on Security Station should reach block for not-owner message");
					ItemStack p2pCard = new ItemStack(P2PContent.managerCard.get());
					check(helper, !GuardRules.mayUse(stranger, helper.getLevel(), absStation, hit, p2pCard),
							"stranger with P2P Manager Card bypassed GuardRules.mayUse on Security Station");
					check(helper, !GuardRules.mayUse(stranger, helper.getLevel(), absStation, hit,
							AEItems.MEMORY_CARD.stack()),
							"stranger with Memory Card bypassed GuardRules.mayUse on Security Station");

					// P2PManagerCardItem.useOn itself must refuse binding on a guarded network for a stranger.
					stranger.setItemInHand(InteractionHand.MAIN_HAND, p2pCard);
					InteractionResult useResult = p2pCard.getItem().useOn(new UseOnContext(stranger,
							InteractionHand.MAIN_HAND, new BlockHitResult(hit, Direction.UP, absStation, false)));
					check(helper, useResult == InteractionResult.FAIL && P2PManagerCardItem.binding(p2pCard) == null,
							"stranger bound P2P Manager Card to guarded network");
				})
				.thenSucceed();
	}

	/** Out-of-range P2P side indices are rejected; spectators cannot use HeldCardMenu, RingMenu or RingActionPayload. */
	static void forgedPacketsAndHeldMenus(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		helper.setBlock(new BlockPos(0, 1, 1), AEBlocks.CREATIVE_ENERGY_CELL.block());
		BlockPos cable = helper.absolutePos(new BlockPos(1, 1, 1));
		PartHelper.setPart(level, cable, null, null, AEParts.GLASS_CABLE.item(AEColor.TRANSPARENT));
		RedstoneP2PTunnelPart downTunnel = PartHelper.setPart(level, cable, Direction.DOWN, null,
				AEParts.REDSTONE_P2P_TUNNEL.asItem());
		RedstoneP2PTunnelPart eastTunnel = PartHelper.setPart(level, cable, Direction.EAST, null,
				AEParts.REDSTONE_P2P_TUNNEL.asItem());

		var viewer = new MenuGuardTests.Viewer(helper, "PacketViewer");
		viewer.setPos(Vec3.atCenterOf(cable).add(0, 1, 0));

		helper.startSequence()
				.thenIdle(BOOT_TICKS)
				.thenExecute(() -> {
					// 1. A forged side (-1 or 99) must fail the packet, not turn into another side.
					ItemStack p2pCard = new ItemStack(P2PContent.managerCard.get());
					P2PManagerCardItem.setBinding(p2pCard, new GridLink(level.dimension(), cable));
					viewer.getInventory().setSelectedSlot(0);
					viewer.getInventory().setItem(0, p2pCard);
					var p2pMenu = viewer.open(new P2PManagerMenu(1, viewer.getInventory()));
					for (int side : new int[] { -1, 99 }) {
						ByteBuf forged = Unpooled.buffer();
						ResourceKey.streamCodec(Registries.DIMENSION).encode(forged, level.dimension());
						BlockPos.STREAM_CODEC.encode(forged, cable);
						ByteBufCodecs.VAR_INT.encode(forged, side);
						try {
							helper.fail("side " + side + " was read as " + PartTarget.STREAM_CODEC.decode(forged));
						} catch (DecoderException expected) {
							// What the connection turns into a disconnect.
						}
					}
					P2PActionPayload.rename(1, new PartTarget(level.dimension(), cable, Direction.EAST), "Named").apply(viewer);
					check(helper, eastTunnel.getCustomName() != null, "a good packet did not rename the tunnel");

					// 2. Spectator cannot keep HeldCardMenus open or mutate cards through packets.
					viewer.spectator = true;
					check(helper, !p2pMenu.stillValid(viewer), "P2PManagerMenu stayed valid for spectator");
					P2PActionPayload.rename(1, new PartTarget(level.dimension(), cable, Direction.DOWN), "SpecName").apply(viewer);
					check(helper, downTunnel.getCustomName() == null, "spectator renamed P2P tunnel");

					ItemStack regCard = new ItemStack(CardContent.regulator.get());
					viewer.getInventory().setItem(0, regCard);
					var regMenu = viewer.open(new RegulatorMenu(2, viewer.getInventory()));
					check(helper, !regMenu.stillValid(viewer), "RegulatorMenu stayed valid for spectator");
					new RegulatorPayload(2, 123).apply(viewer);
					check(helper, RegulatorCardItem.limit(regCard) != 123, "spectator edited Regulator Card");

					ItemStack filterCard = new ItemStack(FilterContent.item.get());
					viewer.getInventory().setItem(0, filterCard);
					var filterMenu = viewer.open(new RuleFilterMenu(3, viewer.getInventory()));
					check(helper, !filterMenu.stillValid(viewer), "RuleFilterMenu stayed valid for spectator");
					RuleFilterPayload.invert(3, true).apply(viewer);
					check(helper, !filterMenu.filter().invert(), "spectator edited Rule Filter");

					// 3. Offhand SWAP (button=40) on the locked held slot must not move the card away.
					viewer.spectator = false;
					int heldMenuSlot = -1;
					for (int i = 0; i < filterMenu.slots.size(); i++) {
						if (filterMenu.getSlot(i).container == viewer.getInventory()
								&& filterMenu.getSlot(i).getContainerSlot() == 0) {
							heldMenuSlot = i;
							break;
						}
					}
					check(helper, heldMenuSlot >= 0, "held slot not found in RuleFilterMenu");
					filterMenu.clicked(heldMenuSlot, 40, ContainerInput.SWAP, viewer);
					check(helper, viewer.getInventory().getItem(0).is(FilterContent.item.get())
							&& viewer.getOffhandItem().isEmpty(), "offhand SWAP moved locked Rule Filter");

					// 4. Spectator cannot keep RingMenu valid or mutate ring via RingActionPayload.
					ItemStack ring = new ItemStack(RingContent.ring.get());
					RingContent.slot.set(viewer, ring);
					var ringMenu = new RingMenu(4, viewer.getInventory());
					viewer.spectator = true;
					check(helper, !ringMenu.stillValid(viewer), "RingMenu stayed valid for spectator");
					new RingActionPayload(RingActionPayload.Action.ADD_WAYPOINT, 0, "SpecBase").apply(viewer);
					new RingActionPayload(RingActionPayload.Action.TOGGLE_CARD, RingCard.HUD.ordinal(), "")
							.apply(viewer);
					ItemStack after = RingContent.slot.get(viewer);
					check(helper, MeRingItem.waypoints(after).isEmpty(), "spectator added ring waypoint");
					check(helper, MeRingItem.options(after).enabled(RingCard.HUD), "spectator toggled ring card");
				})
				.thenSucceed();
	}

	/** Two-player race on Community Terminal: removing an item from the public list blocks an open CraftConfirmMenu. */
	@SuppressWarnings("unchecked")
	static void communityCraftRace(GameTestHelper helper) {
		CraftingQueueBlockEntity queue = CraftingQueueTests.buildNetwork(helper);
		BlockPos termPos = helper.absolutePos(new BlockPos(0, 1, 3));
		PartHelper.setPart(helper.getLevel(), termPos, null, null, AEParts.GLASS_CABLE.item(AEColor.TRANSPARENT));
		var owner = new MenuGuardTests.Viewer(helper, "CommOwner");
		var visitor = new MenuGuardTests.Viewer(helper, "CommVisitor");
		owner.setPos(Vec3.atCenterOf(termPos).add(0, 1, 0));
		visitor.setPos(Vec3.atCenterOf(termPos).add(0, 1, 0));
		var community = (CommunityTerminalPart) PartHelper.setPart(helper.getLevel(), termPos, Direction.UP, owner,
				(IPartItem<?>) CommunityContent.item.get());
		CraftConfirmMenu[] confirm = new CraftConfirmMenu[1];

		helper.startSequence()
				.thenIdle(60)
				.thenExecute(() -> {
					CraftingQueueTests.activeGrid(helper, queue).getStorageService().getInventory()
							.insert(COBBLE, 32, Actionable.MODULATE, IActionSource.empty());
					community.publicConfig().setStack(0, new GenericStack(STONE, 1));
					confirm[0] = new CraftConfirmMenu(1, visitor.getInventory(), community);
					confirm[0].setLocator(MenuLocators.forPart(community));
					check(helper, confirm[0].planJob(STONE, 1, CalculationStrategy.REPORT_MISSING_ITEMS), "no plan");
				})
				.thenWaitUntil(() -> {
					confirm[0].broadcastChanges();
					check(helper, confirm[0].getPlan() != null, "still planning");
				})
				.thenExecute(() -> {
					// Manager removes STONE from the public list while visitor still has the confirm screen open.
					community.publicConfig().setStack(0, null);
					confirm[0].startJob();
					check(helper, queue.cpus().busy() == 0 && queue.queue().isEmpty(),
							"visitor started or queued a craft after manager removed item from public list");
				})
				.thenSucceed();
	}
}
