package com.fiw.synapse.neoforge.gametest;

import static com.fiw.synapse.neoforge.gametest.StockKeeperTests.check;

import java.util.List;
import java.util.stream.Stream;

import com.fiw.synapse.AppliedSynapse;
import com.fiw.synapse.plush.Fi3w0PlushBlock;
import com.fiw.synapse.plush.PlushContent;
import com.fiw.synapse.plush.PufferfishPlushBlock;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

import appeng.core.definitions.AEItems;

/** Server game tests for the Fi3w0 Plush and Pufferfish Plush. */
final class PlushTests {
	private PlushTests() {
	}

	/** Pufferfish plush starts small, stays small if untouched, puffs on use and deflates after PUFF_TICKS. */
	static void pufferfishPuffsAndDeflates(GameTestHelper helper) {
		BlockPos pos = new BlockPos(2, 1, 2);
		helper.setBlock(pos, PlushContent.pufferfishPlush.get().defaultBlockState());
		Player player = helper.makeMockPlayer(GameType.SURVIVAL);

		helper.startSequence()
				.thenIdle(10)
				.thenExecute(() -> {
					// Negative case: untouched plush never puffs on its own.
					BlockState idle = helper.getBlockState(pos);
					check(helper, !idle.getValue(PufferfishPlushBlock.PUFFED), "puffed without interaction");

					BlockPos abs = helper.absolutePos(pos);
					BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(abs), Direction.UP, abs, false);
					InteractionResult result = idle.useWithoutItem(helper.getLevel(), player, hit);
					check(helper, result.consumesAction(), "use did not consume action");

					BlockState puffed = helper.getBlockState(pos);
					check(helper, puffed.getValue(PufferfishPlushBlock.PUFFED), "plush did not puff up");
				})
				.thenIdle(PufferfishPlushBlock.PUFF_TICKS / 2)
				.thenExecute(() -> {
					check(helper, helper.getBlockState(pos).getValue(PufferfishPlushBlock.PUFFED),
							"plush deflated too early");
				})
				.thenIdle(PufferfishPlushBlock.PUFF_TICKS / 2 + 5)
				.thenExecute(() -> {
					check(helper, !helper.getBlockState(pos).getValue(PufferfishPlushBlock.PUFFED),
							"plush did not deflate after " + PufferfishPlushBlock.PUFF_TICKS + " ticks");
				})
				.thenSucceed();
	}

	/** Both plush recipes load; 8 pufferfish in a ring must not craft our pufferfish plush. */
	static void recipesAndFi3w0Plush(GameTestHelper helper) {
		var level = helper.getLevel();
		var recipes = level.getServer().getRecipeManager();
		check(helper, recipes.byKey(ResourceKey.create(Registries.RECIPE, AppliedSynapse.id("fi3w0_plush")))
				.isPresent(), "no fi3w0_plush recipe");
		var parts = Stream.of(Items.STAINED_GLASS_PANE.lime(), Items.PUFFERFISH, Items.CLOCK, Items.AMETHYST_SHARD,
				Items.PRISMARINE_SHARD, AEItems.FLUIX_CRYSTAL.asItem(), Items.WOOL.white(), Items.AIR, Items.AIR)
				.map(ItemStack::new).toList();
		var crafted = recipes.getRecipeFor(RecipeType.CRAFTING,
				CraftingInput.of(3, 3, parts), helper.getLevel());
		check(helper, crafted.isPresent() && crafted.get().id().identifier().equals(AppliedSynapse.id("fi3w0_plush")),
				"one of each does not craft the fi3w0 plush");
		check(helper, recipes.byKey(ResourceKey.create(Registries.RECIPE, AppliedSynapse.id("pufferfish_plush")))
				.isPresent(), "no pufferfish_plush recipe");

		// Eight pufferfish around one white wool.
		ItemStack fish = new ItemStack(Items.PUFFERFISH);
		CraftingInput fishAroundWool = CraftingInput.of(3, 3,
				List.of(fish, fish, fish, fish, new ItemStack(Items.WOOL.white()), fish, fish, fish, fish));
		var validMatch = level.recipeAccess().getRecipeFor(RecipeType.CRAFTING, fishAroundWool, level);
		check(helper, validMatch.isPresent()
				&& validMatch.get().value().assemble(fishAroundWool).is(PlushContent.pufferfishPlush.get().asItem()),
				"pufferfish around white wool did not craft the pufferfish plush");

		// Negative case: the same ring with an empty middle (ExtendedAE fishbig recipe) must NOT craft our plush.
		CraftingInput eightFishRing = CraftingInput.of(3, 3, List.of(
				new ItemStack(Items.PUFFERFISH), new ItemStack(Items.PUFFERFISH), new ItemStack(Items.PUFFERFISH),
				new ItemStack(Items.PUFFERFISH), ItemStack.EMPTY, new ItemStack(Items.PUFFERFISH),
				new ItemStack(Items.PUFFERFISH), new ItemStack(Items.PUFFERFISH), new ItemStack(Items.PUFFERFISH)));
		var ringMatch = level.recipeAccess().getRecipeFor(RecipeType.CRAFTING, eightFishRing, level);
		check(helper, ringMatch.isEmpty()
				|| !ringMatch.get().value().assemble(eightFishRing).is(PlushContent.pufferfishPlush.get().asItem()),
				"8 pufferfish ring clashed with pufferfish plush recipe");

		// Fi3w0 plush places and responds to right-click.
		BlockPos pos = new BlockPos(1, 1, 1);
		helper.setBlock(pos, PlushContent.fi3w0Plush.get().defaultBlockState());
		Player player = helper.makeMockPlayer(GameType.SURVIVAL);
		player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
		BlockPos abs = helper.absolutePos(pos);
		BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(abs), Direction.NORTH, abs, false);
		check(helper, helper.getBlockState(pos).useWithoutItem(level, player, hit).consumesAction(),
				"fi3w0 plush did not respond to right-click");
		// Only an event the block accepts reaches the clients, where it draws the pixels.
		BlockState plush = helper.getBlockState(pos);
		check(helper, plush.triggerEvent(level, abs, 1, 0), "the pixel burst is not sent to clients");
		check(helper, !plush.triggerEvent(level, abs, 2, 0), "the plush took an event it does not know");
		helper.succeed();
	}

	/** The figure looks back at the player from all eight directions, and mirrored builds stay mirrored. */
	static void fi3w0FacesThePlayer(GameTestHelper helper) {
		var block = PlushContent.fi3w0Plush.get();
		Player player = helper.makeMockPlayer(GameType.SURVIVAL);
		player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(block));
		BlockPos abs = helper.absolutePos(new BlockPos(1, 1, 1));
		var hit = new BlockHitResult(Vec3.atCenterOf(abs), Direction.UP, abs, false);
		for (int yaw = -360; yaw <= 360; yaw += 5) {
			player.setYRot(yaw);
			BlockState placed = block.getStateForPlacement(new BlockPlaceContext(player, InteractionHand.MAIN_HAND,
					player.getMainHandItem(), hit));
			float off = Mth.degreesDifferenceAbs(yaw + 180, angle(placed));
			check(helper, off <= 22.5F, "at " + yaw + " degrees the plush looks " + off + " degrees past the player");
		}
		for (BlockState state : block.getStateDefinition().getPossibleStates()) {
			check(helper, Mth.degreesDifferenceAbs(angle(state.mirror(Mirror.FRONT_BACK)), -angle(state)) < 1,
					"mirrored wrong from east to west: " + state);
			check(helper, Mth.degreesDifferenceAbs(angle(state.mirror(Mirror.LEFT_RIGHT)), 180 - angle(state)) < 1,
					"mirrored wrong from north to south: " + state);
			check(helper, Mth.degreesDifferenceAbs(angle(state.rotate(Rotation.CLOCKWISE_90)), angle(state) + 90) < 1,
					"turned wrong: " + state);
		}
		helper.succeed();
	}

	private static float angle(BlockState state) {
		return state.getValue(Fi3w0PlushBlock.FACING).toYRot() + (state.getValue(Fi3w0PlushBlock.DIAGONAL) ? 45 : 0);
	}
}
