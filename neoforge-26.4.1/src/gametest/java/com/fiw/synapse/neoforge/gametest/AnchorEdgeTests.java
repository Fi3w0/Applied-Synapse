package com.fiw.synapse.neoforge.gametest;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import com.fiw.synapse.anchor.AnchorCheckerItem;
import com.fiw.synapse.anchor.AnchorContent;
import com.fiw.synapse.anchor.AnchorLookup;
import com.fiw.synapse.core.anchor.AnchorEntry;
import com.fiw.synapse.core.anchor.AnchorReport;
import com.mojang.authlib.GameProfile;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

import appeng.api.features.IPlayerRegistry;
import appeng.api.parts.PartHelper;
import appeng.api.util.AEColor;
import appeng.blockentity.spatial.SpatialAnchorBlockEntity;
import appeng.core.definitions.AEBlocks;
import appeng.core.definitions.AEParts;

/** Edge-case game tests for the Anchor Checker on unloaded chunks, multi-chunk grids and power loss. */
final class AnchorEdgeTests {
	// Same X as ANCHOR_POS so the energy cell never sits in the X-neighbour chunk when absAnchor.x % 16 == 0.
	private static final BlockPos CELL_POS = new BlockPos(1, 1, 2);
	private static final BlockPos ANCHOR_POS = new BlockPos(1, 1, 1);

	/** Inspecting or clicking an unloaded chunk never loads it; cross-dim, multi-chunk, unpowered and offline owner. */
	static void unloadedChunksAndMultiChunkEdges(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		BlockPos absAnchor = helper.absolutePos(ANCHOR_POS);
		ChunkPos anchorChunk = ChunkPos.containing(absAnchor);
		ChunkPos farUnloaded = new ChunkPos(anchorChunk.x() + 500, anchorChunk.z() + 500);

		// 1. Far chunk starts unloaded and MUST remain unloaded after AnchorLookup.inspect and useOn.
		check(helper, !level.hasChunk(farUnloaded.x(), farUnloaded.z()),
				"test precondition failed: far chunk already loaded");
		AnchorReport farReport = AnchorLookup.inspect(level, farUnloaded);
		check(helper, !farReport.isLoaded() && farReport.anchors().isEmpty(),
				"unloaded chunk reported loaded: " + farReport);
		check(helper, !level.hasChunk(farUnloaded.x(), farUnloaded.z()),
				"AnchorLookup.inspect force-loaded unloaded chunk " + farUnloaded);

		Player user = helper.makeMockPlayer(GameType.SURVIVAL);
		ItemStack stack = new ItemStack(AnchorContent.anchorChecker.get());
		BlockPos farPos = farUnloaded.getWorldPosition().atY(64);
		BlockHitResult farHit = new BlockHitResult(Vec3.atCenterOf(farPos), Direction.UP, farPos, false);
		InteractionResult farUse = AnchorContent.anchorChecker.get()
				.useOn(new UseOnContext(level, user, InteractionHand.MAIN_HAND, stack, farHit));
		check(helper, farUse == InteractionResult.SUCCESS_SERVER, "unexpected far useOn: " + farUse);
		check(helper, !level.hasChunk(farUnloaded.x(), farUnloaded.z()),
				"AnchorCheckerItem.useOn force-loaded unloaded chunk " + farUnloaded);

		// Null player in useOn must return PASS cleanly.
		InteractionResult nullPlayer = AnchorContent.anchorChecker.get()
				.useOn(new UseOnContext(level, null, InteractionHand.MAIN_HAND, stack, farHit));
		check(helper, nullPlayer == InteractionResult.PASS, "null player useOn gave " + nullPlayer);

		// 2. Active anchor with uncached offline owner UUID + cable extending into adjacent chunk.
		UUID offlineUuid = UUID.randomUUID();
		String expectedPrefix = offlineUuid.toString().substring(0, 8);
		int ownerId = IPlayerRegistry.getMapping(level.getServer())
				.getPlayerId(new GameProfile(offlineUuid, "OfflineAnchorOwner"));

		helper.setBlock(CELL_POS, AEBlocks.CREATIVE_ENERGY_CELL.block());
		helper.setBlock(ANCHOR_POS, AEBlocks.SPATIAL_ANCHOR.block());
		SpatialAnchorBlockEntity anchor = helper.getBlockEntity(ANCHOR_POS, SpatialAnchorBlockEntity.class);
		anchor.getMainNode().setOwningPlayerId(ownerId);

		// Extend a high-altitude cable line (y+18) toward the nearer X chunk boundary (<= 8 blocks)
		// so it crosses into an adjacent chunk without straying far across other test plots. Red
		// cable, so it never joins another test's cables (the census edge test's blue bridge).
		Direction crossDir = (absAnchor.getX() & 15) < 8 ? Direction.WEST : Direction.EAST;
		List<BlockPos> cables = new ArrayList<>();
		for (int dy = 1; dy <= 18; dy++) {
			BlockPos p = absAnchor.above(dy);
			PartHelper.setPart(level, p, null, null, AEParts.GLASS_CABLE.item(AEColor.RED));
			cables.add(p);
		}
		BlockPos highStart = absAnchor.above(18);
		int step = 1;
		BlockPos neighborCableAbs;
		while (true) {
			BlockPos p = highStart.relative(crossDir, step);
			if (!ChunkPos.containing(p).equals(anchorChunk)) {
				neighborCableAbs = p;
				break;
			}
			PartHelper.setPart(level, p, null, null, AEParts.GLASS_CABLE.item(AEColor.RED));
			cables.add(p);
			step++;
		}
		final BlockPos crossingCable = neighborCableAbs;
		final ChunkPos neighborChunk = ChunkPos.containing(crossingCable);
		// Ensure neighborChunk is ticking briefly so the crossing cable's onFirstTick joins the grid,
		// then release our temporary ticket once the Spatial Anchor itself holds the chunk.
		boolean tempForced = level.setChunkForced(neighborChunk.x(), neighborChunk.z(), true);
		PartHelper.setPart(level, crossingCable, null, null, AEParts.GLASS_CABLE.item(AEColor.RED));
		cables.add(crossingCable);

		helper.startSequence()
				.thenWaitUntil(() -> check(helper,
						anchor.isActive()
								&& anchor.getLoadedChunks().contains(anchorChunk)
								&& anchor.getLoadedChunks().contains(neighborChunk),
						"anchor did not load both " + anchorChunk + " and " + neighborChunk))
				.thenExecute(() -> {
					if (tempForced) {
						level.setChunkForced(neighborChunk.x(), neighborChunk.z(), false);
					}
					// Both chunks report loaded with the 8-char offline UUID prefix.
					AnchorReport neighborReport = AnchorLookup.inspect(level, neighborChunk);
					AnchorEntry match = neighborReport.anchors().stream()
							.filter(e -> e.x() == absAnchor.getX() && e.y() == absAnchor.getY()
									&& e.z() == absAnchor.getZ())
							.findFirst()
							.orElse(null);
					check(helper, match != null && match.active() && expectedPrefix.equals(match.owner()),
							"neighbor chunk mismatch: " + neighborReport);

					// Cross-dimension isolation: Nether at same ChunkPos must NOT report this overworld anchor.
					ServerLevel nether = level.getServer().getLevel(Level.NETHER);
					if (nether != null) {
						AnchorReport netherReport = AnchorLookup.inspect(nether, anchorChunk);
						check(helper, !netherReport.isLoaded(),
								"overworld anchor leaked into nether: " + netherReport);
					}

					// Remove the crossing cable: neighborChunk must be released while anchorChunk stays loaded.
					level.destroyBlock(crossingCable, false);
				})
				// Only this anchor must let go: another test's anchor may hold the same chunk.
				.thenWaitUntil(() -> check(helper,
						AnchorLookup.inspect(level, neighborChunk).anchors().stream()
								.noneMatch(e -> e.x() == absAnchor.getX() && e.y() == absAnchor.getY()
										&& e.z() == absAnchor.getZ()),
						"neighbor chunk still reported loaded after cable removed; nodes there: "
								+ nodesIn(anchor, neighborChunk)))
				.thenExecute(() -> {
					check(helper, AnchorLookup.inspect(level, anchorChunk).isLoaded(),
							"anchor's own chunk unexpectedly unloaded");

					// Cut power: during grace period anchor stays in loadedChunks but reports inactive.
					helper.setBlock(CELL_POS, Blocks.AIR);
				})
				.thenWaitUntil(() -> check(helper, !anchor.isActive(), "anchor stayed active without power"))
				.thenExecute(() -> {
					AnchorReport unpoweredReport = AnchorLookup.inspect(level, anchorChunk);
					AnchorEntry unpoweredMatch = unpoweredReport.anchors().stream()
							.filter(e -> e.x() == absAnchor.getX() && e.y() == absAnchor.getY()
									&& e.z() == absAnchor.getZ())
							.findFirst()
							.orElse(null);
					check(helper, unpoweredMatch != null && !unpoweredMatch.active(),
							"expected inactive anchor during grace period: " + unpoweredReport);
					List<Component> lines = AnchorCheckerItem.formatMessages(
							AnchorReport.of(anchorChunk.x(), anchorChunk.z(), List.of(unpoweredMatch)));
					check(helper, lines.size() == 1 && lines.getFirst().getString().contains("powerless"),
							"unexpected inactive message: " + lines);

					// Clean up all placed blocks so the anchor releases all chunks and leaves no stray grid.
					level.destroyBlock(absAnchor, false);
					level.destroyBlock(helper.absolutePos(CELL_POS), false);
					for (BlockPos cable : cables) {
						level.destroyBlock(cable, false);
					}
				})
				.thenSucceed();
	}

	private static void check(GameTestHelper helper, boolean condition, String message) {
		helper.assertTrue(condition, Component.literal(message));
	}

	private AnchorEdgeTests() {
	}

	/** Where this anchor's network still has nodes inside {@code chunk}, for the failure message. */
	private static String nodesIn(SpatialAnchorBlockEntity anchor, ChunkPos chunk) {
		var grid = anchor.getMainNode().getGrid();
		if (grid == null) {
			return "no grid";
		}
		StringBuilder out = new StringBuilder();
		for (var node : grid.getNodes()) {
			if (node instanceof appeng.me.InWorldGridNode world && ChunkPos.containing(world.getLocation()).equals(chunk)) {
				out.append(node.getOwner().getClass().getSimpleName()).append('@').append(world.getLocation()).append(' ');
			}
		}
		return out.isEmpty() ? "none, loaded " + anchor.getLoadedChunks() : out.toString();
	}
}
