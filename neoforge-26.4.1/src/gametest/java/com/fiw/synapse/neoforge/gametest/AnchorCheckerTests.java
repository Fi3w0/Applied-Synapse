package com.fiw.synapse.neoforge.gametest;

import java.util.List;
import java.util.UUID;

import com.fiw.synapse.AppliedSynapse;
import com.fiw.synapse.anchor.AnchorCheckerItem;
import com.fiw.synapse.anchor.AnchorContent;
import com.fiw.synapse.anchor.AnchorLookup;
import com.fiw.synapse.core.anchor.AnchorEntry;
import com.fiw.synapse.core.anchor.AnchorReport;
import com.mojang.authlib.GameProfile;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.players.NameAndId;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

import appeng.api.features.IPlayerRegistry;
import appeng.blockentity.spatial.SpatialAnchorBlockEntity;
import appeng.core.definitions.AEBlocks;

/** Game tests for the Anchor Checker hand tool on a real server and AE2 network. */
final class AnchorCheckerTests {
	private static final BlockPos CELL_POS = new BlockPos(0, 1, 1);
	private static final BlockPos ANCHOR_POS = new BlockPos(1, 1, 1);

	/** An active Spatial Anchor is detected with its owner and position, and the survival recipe loads. */
	static void detectsActiveSpatialAnchorAndOwner(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		GameProfile ownerProfile = new GameProfile(UUID.randomUUID(), "AnchorOwner");
		level.getServer().services().nameToIdCache().add(new NameAndId(ownerProfile));
		int ownerId = IPlayerRegistry.getMapping(level.getServer()).getPlayerId(ownerProfile);

		helper.setBlock(CELL_POS, AEBlocks.CREATIVE_ENERGY_CELL.block());
		helper.setBlock(ANCHOR_POS, AEBlocks.SPATIAL_ANCHOR.block());
		SpatialAnchorBlockEntity anchor = helper.getBlockEntity(ANCHOR_POS, SpatialAnchorBlockEntity.class);
		anchor.getMainNode().setOwningPlayerId(ownerId);

		BlockPos absAnchor = helper.absolutePos(ANCHOR_POS);
		ChunkPos chunk = ChunkPos.containing(absAnchor);

		helper.startSequence()
				.thenWaitUntil(() -> check(helper,
						anchor.isActive() && anchor.getLoadedChunks().contains(chunk),
						"anchor did not force-load chunk " + chunk))
				.thenExecute(() -> {
					AnchorReport report = AnchorLookup.inspect(level, chunk);
					check(helper, report.isLoaded(), "expected chunk to be reported as loaded");
					AnchorEntry match = report.anchors().stream()
							.filter(e -> e.x() == absAnchor.getX()
									&& e.y() == absAnchor.getY()
									&& e.z() == absAnchor.getZ())
							.findFirst()
							.orElse(null);
					check(helper, match != null, "anchor missing from report: " + report.anchors());
					check(helper, "AnchorOwner".equals(match.owner()), "wrong owner: " + match.owner());
					check(helper, match.active(), "expected active anchor");

					// Use the item in air and on a block as a player positioned at the anchor.
					Player user = helper.makeMockPlayer(GameType.SURVIVAL);
					user.setPos(absAnchor.getX() + 0.5, absAnchor.getY() + 1.0, absAnchor.getZ() + 0.5);
					ItemStack stack = new ItemStack(AnchorContent.anchorChecker.get());
					user.setItemInHand(InteractionHand.MAIN_HAND, stack);
					InteractionResult airResult = AnchorContent.anchorChecker.get()
							.use(level, user, InteractionHand.MAIN_HAND);
					check(helper, airResult == InteractionResult.SUCCESS_SERVER,
							"unexpected use result: " + airResult);
					BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(absAnchor), Direction.UP, absAnchor, false);
					InteractionResult blockResult = AnchorContent.anchorChecker.get()
							.useOn(new UseOnContext(level, user, InteractionHand.MAIN_HAND, stack, hit));
					check(helper, blockResult == InteractionResult.SUCCESS_SERVER,
							"unexpected useOn result: " + blockResult);

					// Confirm the survival recipe loaded into the server recipe manager.
					var recipeKey = ResourceKey.create(Registries.RECIPE, AppliedSynapse.id("anchor_checker"));
					check(helper, level.getServer().getRecipeManager().byKey(recipeKey).isPresent(),
							"anchor_checker survival recipe not loaded");

					// Clean up so the chunk is released.
					level.destroyBlock(absAnchor, false);
				})
				.thenSucceed();
	}

	/** Negative cases: an unanchored chunk reports unloaded, and removing an anchor clears it. */
	static void reportsUnloadedWithoutAnchorAndAfterRemoval(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		BlockPos absAnchor = helper.absolutePos(ANCHOR_POS);
		ChunkPos emptyChunk = new ChunkPos(ChunkPos.containing(absAnchor).x() + 50,
				ChunkPos.containing(absAnchor).z() + 50);

		AnchorReport emptyReport = AnchorLookup.inspect(level, emptyChunk);
		check(helper, !emptyReport.isLoaded(), "expected empty chunk to be unloaded: " + emptyReport);
		List<Component> emptyLines = AnchorCheckerItem.formatMessages(emptyReport);
		check(helper, emptyLines.size() == 1 && emptyLines.getFirst().getString().contains("not kept loaded"),
				"unexpected unloaded message: " + emptyLines);

		// Place an active anchor, verify it loads, then destroy it and verify it disappears.
		helper.setBlock(CELL_POS, AEBlocks.CREATIVE_ENERGY_CELL.block());
		helper.setBlock(ANCHOR_POS, AEBlocks.SPATIAL_ANCHOR.block());
		SpatialAnchorBlockEntity anchor = helper.getBlockEntity(ANCHOR_POS, SpatialAnchorBlockEntity.class);
		ChunkPos anchorChunk = ChunkPos.containing(absAnchor);

		helper.startSequence()
				.thenWaitUntil(() -> check(helper,
						anchor.isActive() && anchor.getLoadedChunks().contains(anchorChunk),
						"anchor did not activate"))
				.thenExecute(() -> level.destroyBlock(absAnchor, false))
				.thenIdle(2)
				.thenExecute(() -> {
					AnchorReport after = AnchorLookup.inspect(level, anchorChunk);
					boolean stillPresent = after.anchors().stream()
							.anyMatch(e -> e.x() == absAnchor.getX()
									&& e.y() == absAnchor.getY()
									&& e.z() == absAnchor.getZ());
					check(helper, !stillPresent, "destroyed anchor still reported: " + after);
				})
				.thenSucceed();
	}

	private static void check(GameTestHelper helper, boolean condition, String message) {
		helper.assertTrue(condition, Component.literal(message));
	}

	private AnchorCheckerTests() {
	}
}
