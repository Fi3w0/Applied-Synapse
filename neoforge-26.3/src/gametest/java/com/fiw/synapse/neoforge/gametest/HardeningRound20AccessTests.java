package com.fiw.synapse.neoforge.gametest;

import static com.fiw.synapse.neoforge.gametest.AutomationNetwork.check;
import static com.fiw.synapse.neoforge.gametest.SecurityNetwork.BOOT_TICKS;
import static com.fiw.synapse.neoforge.gametest.SecurityNetwork.STATION;
import static com.fiw.synapse.neoforge.gametest.SecurityNetwork.station;

import com.fiw.synapse.admin.FeatureToggleManager;
import com.fiw.synapse.bus.BusContent;
import com.fiw.synapse.bus.RuleBusMenu;
import com.fiw.synapse.bus.RuleBusPayload;
import com.fiw.synapse.bus.RuleImportBusPart;
import com.fiw.synapse.community.CommunityContent;
import com.fiw.synapse.community.CommunityTerminalPart;
import com.fiw.synapse.core.admin.FeatureId;
import com.fiw.synapse.crafting.queue.CraftingQueueBlockEntity;
import com.fiw.synapse.grid.PartTarget;
import com.fiw.synapse.terminal.EmitterEditPayload;

import io.netty.buffer.Unpooled;
import io.netty.handler.codec.DecoderException;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

import appeng.api.config.Actionable;
import appeng.api.networking.crafting.CalculationStrategy;
import appeng.api.networking.security.IActionSource;
import appeng.api.parts.IPartItem;
import appeng.api.parts.PartHelper;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.GenericStack;
import appeng.api.util.AEColor;
import appeng.core.definitions.AEAttachmentTypes;
import appeng.core.definitions.AEBlocks;
import appeng.core.definitions.AEParts;
import appeng.menu.locator.MenuLocators;
import appeng.menu.me.crafting.CraftConfirmMenu;

/** Hardening round 20: CraftConfirm reach/removal, forged emitter sides, priority toggle and part placement bypasses. */
final class HardeningRound20AccessTests {
	private static final AEItemKey STONE = AEItemKey.of(Items.STONE);
	private static final AEItemKey COBBLE = AEItemKey.of(Items.COBBLESTONE);

	private HardeningRound20AccessTests() {
	}

	/** CraftConfirmMenu refuses to start a job once the viewer walked away or the Community Terminal was removed. */
	@SuppressWarnings("unchecked")
	static void craftConfirmRemovedAndFar(GameTestHelper helper) {
		CraftingQueueBlockEntity queue = CraftingQueueTests.buildNetwork(helper);
		BlockPos termPos = helper.absolutePos(new BlockPos(0, 1, 3));
		PartHelper.setPart(helper.getLevel(), termPos, null, null, AEParts.GLASS_CABLE.item(AEColor.TRANSPARENT));
		var owner = new MenuGuardTests.Viewer(helper, "ConfirmOwner20");
		var visitor = new MenuGuardTests.Viewer(helper, "ConfirmVisitor20");
		Vec3 near = Vec3.atCenterOf(termPos).add(0, 1, 0);
		owner.setPos(near);
		visitor.setPos(near);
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
					visitor.setPos(near.add(50, 0, 0));
					confirm[0].startJob();
					check(helper, queue.cpus().busy() == 0 && queue.queue().isEmpty(),
							"visitor started a craft 50 blocks away from the Community Terminal");

					visitor.setPos(near);
					PartHelper.getPartHost(helper.getLevel(), termPos).removePartFromSide(Direction.UP);
					confirm[0].startJob();
					check(helper, queue.cpus().busy() == 0 && queue.queue().isEmpty(),
							"visitor started a craft after the Community Terminal was removed");
				})
				.thenSucceed();
	}

	/** Forged an out-of-range sides in EmitterEditPayload are rejected; disabled priority_bounds rejects toggle packets. */
	@SuppressWarnings("unchecked")
	static void forgedEmitterSideAndPriorityToggle(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		helper.setBlock(new BlockPos(0, 1, 1), AEBlocks.CREATIVE_ENERGY_CELL.block());
		BlockPos cable = helper.absolutePos(new BlockPos(1, 1, 1));
		PartHelper.setPart(level, cable, null, null, AEParts.GLASS_CABLE.item(AEColor.TRANSPARENT));
		var importBus = (RuleImportBusPart) PartHelper.setPart(level, cable, Direction.SOUTH, null,
				(IPartItem<?>) BusContent.importBus.get());
		var viewer = new MenuGuardTests.Viewer(helper, "ForgedViewer20");
		viewer.setPos(Vec3.atCenterOf(cable).add(0, 1, 0));

		for (int badSide : new int[] { 6, -1, 99 }) {
			FriendlyByteBuf raw = new FriendlyByteBuf(Unpooled.buffer());
			raw.writeResourceKey(level.dimension());
			raw.writeBlockPos(cable);
			raw.writeVarInt(badSide);
			boolean rejected = false;
			try {
				PartTarget.STREAM_CODEC.decode(raw);
			} catch (IllegalArgumentException | DecoderException expected) {
				rejected = true;
			}
			check(helper, rejected, "PartTarget.STREAM_CODEC accepted an out-of-range side " + badSide);
		}

		RegistryFriendlyByteBuf payloadBuf = new RegistryFriendlyByteBuf(Unpooled.buffer(), level.registryAccess());
		payloadBuf.writeVarInt(1);
		payloadBuf.writeVarInt(EmitterEditPayload.Op.RENAME.ordinal());
		payloadBuf.writeVarInt(1);
		payloadBuf.writeResourceKey(level.dimension());
		payloadBuf.writeBlockPos(cable);
		payloadBuf.writeByte(6);
		payloadBuf.writeUtf("Hijacked");
		payloadBuf.writeVarLong(0L);
		payloadBuf.writeVarLong(0L);
		boolean payloadRejected = false;
		try {
			EmitterEditPayload.STREAM_CODEC.decode(payloadBuf);
		} catch (IllegalArgumentException | DecoderException expected) {
			payloadRejected = true;
		}
		check(helper, payloadRejected, "EmitterEditPayload.STREAM_CODEC accepted forged side byte 6");

		helper.startSequence()
				.thenIdle(BOOT_TICKS)
				.thenExecute(() -> {
					var menu = viewer.open(new RuleBusMenu(BusContent.menu.get(), 1, viewer.getInventory(), importBus));
					check(helper, menu.stillValid(viewer), "RuleBusMenu should be valid");
					FeatureToggleManager.setEnabled(FeatureId.PRIORITY_BOUNDS.id(), false);
					try {
						new RuleBusPayload(1, RuleBusPayload.Op.BOUND_ON).apply(viewer);
						check(helper, !importBus.boundEnabled(),
								"RuleBusPayload toggled priority bound while priority_bounds was disabled");
					} finally {
						FeatureToggleManager.setEnabled(FeatureId.PRIORITY_BOUNDS.id(), true);
					}
				})
				.thenSucceed();
	}

	/** Strangers cannot bypass Security Station part-placement checks via replaceable blocks or Ctrl-inverted placement. */
	static void partPlacementBypassGrassAndCtrl(GameTestHelper helper) {
		SecurityNetwork.build(helper, AEParts.TERMINAL.get());
		var owner = new MenuGuardTests.Viewer(helper, "PlaceOwner20");
		var stranger = new MenuGuardTests.Viewer(helper, "PlaceStranger20");
		station(helper, STATION, owner);

		// Layout around CABLE (2,1,1): grass directly south at (2,1,2); solid stone at (2,1,3).
		BlockPos grassRel = new BlockPos(2, 1, 2);
		BlockPos stoneRel = new BlockPos(2, 1, 3);
		helper.setBlock(grassRel, Blocks.SHORT_GRASS);
		helper.setBlock(stoneRel, Blocks.STONE);

		helper.startSequence()
				.thenIdle(BOOT_TICKS)
				.thenExecute(() -> {
					ItemStack bus = new ItemStack(AEParts.IMPORT_BUS.asItem());
					stranger.setItemInHand(InteractionHand.MAIN_HAND, bus);

					// 1. Clicking the SOUTH face of short grass adjacent to CABLE places at grassRel (touching CABLE).
					BlockPos absGrass = helper.absolutePos(grassRel);
					var grassHit = new BlockHitResult(Vec3.atCenterOf(absGrass), Direction.SOUTH, absGrass, false);
					var grassEvent = new PlayerInteractEvent.RightClickBlock(stranger, InteractionHand.MAIN_HAND,
							absGrass, grassHit);
					NeoForge.EVENT_BUS.post(grassEvent);
					check(helper, grassEvent.isCanceled(),
							"stranger bypassed Security Station by placing a bus into short grass next to the network");

					// 2. Clicking SOUTH face of stone at (2,1,3) with Ctrl flips face to NORTH -> (2,1,2) touching CABLE.
					helper.setBlock(grassRel, Blocks.AIR);
					BlockPos absStone = helper.absolutePos(stoneRel);
					var stoneHit = new BlockHitResult(Vec3.atCenterOf(absStone), Direction.SOUTH, absStone, false);
					stranger.setData(AEAttachmentTypes.HOLDING_CTRL, true);
					try {
						var ctrlEvent = new PlayerInteractEvent.RightClickBlock(stranger, InteractionHand.MAIN_HAND,
								absStone, stoneHit);
						NeoForge.EVENT_BUS.post(ctrlEvent);
						check(helper, ctrlEvent.isCanceled(),
								"stranger bypassed Security Station with Ctrl-inverted part placement next to the network");
					} finally {
						stranger.setData(AEAttachmentTypes.HOLDING_CTRL, false);
					}

					// 3. Same click without Ctrl places at (2,1,4), two blocks away from CABLE: stays allowed.
					var plainEvent = new PlayerInteractEvent.RightClickBlock(stranger, InteractionHand.MAIN_HAND,
							absStone, stoneHit);
					NeoForge.EVENT_BUS.post(plainEvent);
					check(helper, !plainEvent.isCanceled(),
							"legitimate part placement two blocks away from a guarded network was wrongly blocked");
				})
				.thenSucceed();
	}
}
