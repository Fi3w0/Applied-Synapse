package com.fiw.synapse.neoforge.gametest;

import static com.fiw.synapse.neoforge.gametest.StockKeeperTests.check;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import com.fiw.synapse.AppliedSynapse;
import com.fiw.synapse.admin.FeatureToggleManager;
import com.fiw.synapse.anchor.AnchorContent;
import com.fiw.synapse.plush.PlushContent;
import com.mojang.authlib.GameProfile;
import com.mojang.brigadier.exceptions.CommandSyntaxException;

import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/**
 * Server game tests for admin feature toggles: live craft blocking, interaction gating,
 * command permissions and unknown-feature rejection. Each test runs synchronously in one tick
 * and restores every toggle in {@code finally} so concurrent tests are never disturbed.
 */
final class AdminToggleTests {
	private AdminToggleTests() {
	}

	/** Disabling a feature blocks crafting and usage immediately while keeping its recipe registered. */
	static void blocksCraftingAndUsageLive(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		List<Component> output = new ArrayList<>();
		CommandSourceStack op = TestCommands.operator(level, output);
		BlockPos pos = new BlockPos(1, 1, 1);
		helper.setBlock(pos, PlushContent.pufferfishPlush.get().defaultBlockState());
		FakePlayer player = player(level, "TogglePlayer");
		ItemStack fish = new ItemStack(Items.PUFFERFISH);
		CraftingInput fishAroundWool = CraftingInput.of(3, 3,
				List.of(fish, fish, fish, fish, new ItemStack(Items.WOOL.white()), fish, fish, fish, fish));

		try {
			check(helper, level.recipeAccess().getRecipeFor(RecipeType.CRAFTING, fishAroundWool, level).isPresent(),
					"pufferfish_plush recipe should match while enabled");

			int setOff = TestCommands.run(level, "synapse toggle set pufferfish_plush false", op);
			check(helper, setOff == 1, "toggle set false returned " + setOff);
			check(helper, !FeatureToggleManager.isEnabled("pufferfish_plush"), "feature remained enabled");

			// Recipe stays registered (worlds do not break) but crafting lookup returns empty.
			check(helper, level.getServer().getRecipeManager()
					.byKey(ResourceKey.create(Registries.RECIPE, AppliedSynapse.id("pufferfish_plush")))
					.isPresent(), "disabled recipe disappeared from registry");
			check(helper, level.recipeAccess().getRecipeFor(RecipeType.CRAFTING, fishAroundWool, level).isEmpty(),
					"disabled item was still craftable");

			// Right-clicking the disabled block is canceled.
			BlockPos abs = helper.absolutePos(pos);
			var blockEvent = new PlayerInteractEvent.RightClickBlock(player, InteractionHand.MAIN_HAND, abs,
					new BlockHitResult(Vec3.atCenterOf(abs), Direction.UP, abs, false));
			NeoForge.EVENT_BUS.post(blockEvent);
			check(helper, blockEvent.isCanceled(), "disabled block interaction was not blocked");

			// Right-clicking a disabled hand tool is canceled.
			check(helper, TestCommands.run(level, "synapse toggle set anchor_checker false", op) == 1,
					"could not disable anchor_checker");
			player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(AnchorContent.anchorChecker.get()));
			var itemEvent = new PlayerInteractEvent.RightClickItem(player, InteractionHand.MAIN_HAND);
			NeoForge.EVENT_BUS.post(itemEvent);
			check(helper, itemEvent.isCanceled(), "disabled hand item was not blocked");

			// Re-enabling restores crafting and interaction immediately without reload.
			check(helper, TestCommands.run(level, "synapse toggle set pufferfish_plush true", op) == 1,
					"could not re-enable pufferfish_plush");
			check(helper, level.recipeAccess().getRecipeFor(RecipeType.CRAFTING, fishAroundWool, level).isPresent(),
					"re-enabled item did not become craftable again");
			var reEnabledEvent = new PlayerInteractEvent.RightClickBlock(player, InteractionHand.MAIN_HAND, abs,
					new BlockHitResult(Vec3.atCenterOf(abs), Direction.UP, abs, false));
			player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
			NeoForge.EVENT_BUS.post(reEnabledEvent);
			check(helper, !reEnabledEvent.isCanceled(), "re-enabled block remained blocked");
		} finally {
			FeatureToggleManager.setEnabled("pufferfish_plush", true);
			FeatureToggleManager.setEnabled("anchor_checker", true);
		}
		helper.succeed();
	}

	/** Negative cases: non-operators cannot run /synapse toggle, unknown feature ids are rejected, reload works. */
	static void rejectsNonOpsAndUnknownIds(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		List<Component> output = new ArrayList<>();
		CommandSourceStack op = TestCommands.operator(level, output);
		FakePlayer plain = player(level, "NonOpToggle");

		try {
			// Negative case 1: unknown feature id fails cleanly.
			int unknown = TestCommands.run(level, "synapse toggle set not_a_real_feature false", op);
			check(helper, unknown == 0, "unknown feature returned " + unknown);
			check(helper, !FeatureToggleManager.hasAnyDisabled(), "unknown feature changed state");

			// Negative case 2: plain player without op permission cannot execute /synapse toggle.
			boolean denied = false;
			try {
				level.getServer().getCommands().getDispatcher()
						.execute("synapse toggle set me_ring false", plain.createCommandSourceStack());
			} catch (CommandSyntaxException expected) {
				denied = true;
			}
			check(helper, denied && FeatureToggleManager.isEnabled("me_ring"),
					"non-operator was able to toggle a feature");

			// List, get, and reload subcommands work and persist through disk.
			check(helper, TestCommands.run(level, "synapse toggle set census_command false", op) == 1, "could not disable census");
			check(helper, TestCommands.run(level, "synapse census", op) == 0, "disabled census command still ran");
			check(helper, TestCommands.run(level, "synapse toggle list", op) >= 1, "list did not report disabled feature");
			check(helper, TestCommands.run(level, "synapse toggle get census_command", op) == 0, "get did not report off");
			check(helper, TestCommands.run(level, "synapse toggle reload", op) == 1, "reload failed");
			check(helper, !FeatureToggleManager.isEnabled("census_command"),
					"reload did not keep saved disabled state");
		} finally {
			FeatureToggleManager.setEnabled("census_command", true);
			FeatureToggleManager.setEnabled("me_ring", true);
		}
		helper.succeed();
	}

	private static FakePlayer player(ServerLevel level, String name) {
		return FakePlayerFactory.get(level, new GameProfile(UUID.nameUUIDFromBytes(name.getBytes()), name));
	}
}
