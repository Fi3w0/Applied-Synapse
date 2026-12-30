package com.fiw.synapse.neoforge.gametest;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;

import com.fiw.synapse.core.scanner.ProblemBox;
import com.fiw.synapse.core.scanner.ProblemKind;
import com.fiw.synapse.core.scanner.ScannerSettings;
import com.fiw.synapse.grid.GridLink;
import com.fiw.synapse.grid.GridLookup;
import com.fiw.synapse.scanner.NetworkScannerItem;
import com.fiw.synapse.scanner.Problem;
import com.fiw.synapse.scanner.ProblemCollector;
import com.fiw.synapse.scanner.ScannerAccess;
import com.fiw.synapse.scanner.ScannerContent;
import com.fiw.synapse.scanner.ScannerReport;
import com.fiw.synapse.scanner.ScannerRun;
import com.mojang.authlib.GameProfile;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.common.util.FakePlayerFactory;

import appeng.api.config.Actionable;
import appeng.api.crafting.PatternDetailsHelper;
import appeng.api.features.IPlayerRegistry;
import appeng.api.ids.AEComponents;
import appeng.api.networking.IGrid;
import appeng.api.parts.PartHelper;
import appeng.api.util.AEColor;
import appeng.blockentity.crafting.PatternProviderBlockEntity;
import appeng.blockentity.misc.InterfaceBlockEntity;
import appeng.core.definitions.AEBlocks;
import appeng.core.definitions.AEParts;
import appeng.crafting.pattern.EncodedCraftingPattern;

/** Server game tests for the Network Scanner. */
final class ScannerTests {
	private static final int BOOT_TICKS = 60;
	private static final int ROW = 9;

	private ScannerTests() {
	}

	/** Without power the report does not call the network fine; a problem it still knows is listed. */
	static void reportWithoutPower(GameTestHelper helper) {
		var level = helper.getLevel().dimension();
		check(helper, keys(new ProblemCollector.Scan(false, List.of()), level).equals(List.of("no_power")),
				"without power: " + keys(new ProblemCollector.Scan(false, List.of()), level));
		check(helper, keys(new ProblemCollector.Scan(true, List.of()), level).equals(List.of("none")),
				"with power: " + keys(new ProblemCollector.Scan(true, List.of()), level));
		var known = new Problem(level, new ProblemBox(ProblemKind.UNLOADED, 0, 0, 0, 0, 0, 0), Component.literal("Drive"),
				Component.empty());
		check(helper, keys(new ProblemCollector.Scan(false, List.of(known)), level).size() == 3,
				"no power and one problem: " + keys(new ProblemCollector.Scan(false, List.of(known)), level));
		helper.succeed();
	}

	/** The last part of each line's translation key. */
	private static List<String> keys(ProblemCollector.Scan scan, ResourceKey<Level> level) {
		return ScannerReport.lines(scan, level, Vec3.ZERO).stream()
				.map(line -> line.getContents() instanceof TranslatableContents text
						? text.getKey().substring(text.getKey().lastIndexOf('.') + 1) : line.getString())
				.toList();
	}

	/**
	 * Nine interfaces on a network without a controller: AE2 gives none of them a channel (8 at
	 * most). Removing one fixes all of them, and the removed one is not reported as unloaded.
	 */
	static void findsDevicesWithoutChannels(GameTestHelper helper) {
		BlockPos cable = buildRow(helper, ROW);
		GridLink link = link(helper, cable);
		helper.startSequence()
				.thenIdle(BOOT_TICKS)
				.thenExecute(() -> {
					var problems = scan(helper, link, cable);
					check(helper, count(problems, ProblemKind.NO_CHANNEL) == ROW,
							"expected " + ROW + " devices without a channel, got " + problems);
					helper.setBlock(square(ROW - 1), Blocks.AIR);
				})
				.thenIdle(BOOT_TICKS)
				.thenExecute(() -> {
					var problems = scan(helper, link, cable);
					check(helper, problems.isEmpty(), "8 interfaces fit an ad-hoc network, got " + problems);
				})
				.thenSucceed();
	}

	/** A provider with a pattern whose recipe is gone is reported; one with valid patterns is not. */
	static void findsBrokenPatterns(GameTestHelper helper) {
		BlockPos cable = buildRow(helper, 0);
		BlockPos broken = new BlockPos(1, 1, 1);
		BlockPos valid = new BlockPos(2, 1, 1);
		helper.setBlock(broken, AEBlocks.PATTERN_PROVIDER.block());
		helper.setBlock(valid, AEBlocks.PATTERN_PROVIDER.block());
		ItemStack pattern = nuggetPattern(helper);
		ItemStack stale = stalePattern(helper);
		helper.getBlockEntity(broken, PatternProviderBlockEntity.class).getLogic().getPatternInv().addItems(pattern.copy());
		helper.getBlockEntity(broken, PatternProviderBlockEntity.class).getLogic().getPatternInv().addItems(stale);
		helper.getBlockEntity(valid, PatternProviderBlockEntity.class).getLogic().getPatternInv().addItems(pattern);
		GridLink link = link(helper, cable);
		helper.startSequence()
				.thenIdle(BOOT_TICKS)
				.thenExecute(() -> {
					var problems = scan(helper, link, cable);
					var brokenOnes = problems.stream().filter(p -> p.box().kind() == ProblemKind.BROKEN_PATTERN).toList();
					check(helper, brokenOnes.size() == 1, "expected one provider with broken patterns, got " + problems);
					BlockPos at = helper.absolutePos(broken);
					check(helper, brokenOnes.get(0).box().minX() == at.getX() && brokenOnes.get(0).box().minZ() == at.getZ(),
							"the wrong provider was reported");
					check(helper, brokenOnes.get(0).detail().getString().contains("1 of 2"),
							"detail should count 1 of 2 patterns: " + brokenOnes.get(0).detail().getString());
				})
				.thenSucceed();
	}

	/** The owner links and scans; a stranger can neither link nor scan with a scanner linked by someone else. */
	static void onlyOwnersSeeANetwork(GameTestHelper helper) {
		BlockPos cable = buildRow(helper, 1);
		ServerLevel level = helper.getLevel();
		FakePlayer owner = player(level, "ScanOwner");
		FakePlayer stranger = player(level, "ScanStranger");
		helper.getBlockEntity(new BlockPos(1, 1, 1), InterfaceBlockEntity.class).getMainNode()
				.setOwningPlayerId(IPlayerRegistry.getMapping(level.getServer()).getPlayerId(owner.getGameProfile()));
		helper.startSequence()
				.thenIdle(BOOT_TICKS)
				.thenExecute(() -> {
					IGrid grid = GridLookup.find(level, helper.absolutePos(cable));
					check(helper, grid != null, "no grid");
					check(helper, ScannerAccess.canView(owner, grid, ScannerSettings.DEFAULTS), "the owner cannot see the network");
					check(helper, !ScannerAccess.canView(stranger, grid, ScannerSettings.DEFAULTS), "a stranger can see the network");
					ItemStack scanner = charged();
					scanner.set(ScannerContent.link.get(), link(helper, cable));
					check(helper, ScannerRun.scan(owner, scanner, ScannerSettings.DEFAULTS) != null,
							"the owner's scan failed");
					double before = energy(scanner);
					check(helper, ScannerRun.scan(stranger, scanner, ScannerSettings.DEFAULTS) == null,
							"a stranger scanned with someone else's scanner");
					check(helper, energy(scanner) == before, "a refused scan used energy");
				})
				.thenSucceed();
	}

	/** Each scan takes its energy; an empty or unlinked scanner does not scan. */
	static void scansCostEnergy(GameTestHelper helper) {
		BlockPos cable = buildRow(helper, 1);
		FakePlayer owner = player(helper.getLevel(), "ScanEnergy");
		helper.startSequence()
				.thenIdle(BOOT_TICKS)
				.thenExecute(() -> {
					var settings = new ScannerSettings(20, 64, 256, 30, 20, 100_000, 4096, false);
					ItemStack scanner = charged();
					check(helper, ScannerRun.scan(owner, scanner, settings) == null, "an unlinked scanner scanned");
					scanner.set(ScannerContent.link.get(), link(helper, cable));
					double full = energy(scanner);
					check(helper, ScannerRun.scan(owner, scanner, settings) != null, "a charged scanner did not scan");
					check(helper, Math.abs(full - energy(scanner) - 20) < 0.01, "a scan should cost 20 AE");
					ItemStack empty = new ItemStack(ScannerContent.scanner.get());
					empty.set(ScannerContent.link.get(), link(helper, cable));
					check(helper, ScannerRun.scan(owner, empty, settings) == null, "an empty scanner scanned");
				})
				.thenSucceed();
	}

	/** {@code /synapse problems} reports for an operator and refuses a player with no device there. */
	static void commandReportsForOperators(GameTestHelper helper) {
		BlockPos cable = buildRow(helper, ROW);
		ServerLevel level = helper.getLevel();
		helper.startSequence()
				.thenIdle(BOOT_TICKS)
				.thenExecute(() -> {
					BlockPos at = helper.absolutePos(cable);
					String command = "synapse problems " + at.getX() + " " + at.getY() + " " + at.getZ();
					List<Component> lines = new ArrayList<>();
					int found = TestCommands.run(level, command, TestCommands.operator(level, lines));
					check(helper, found == ROW, "the command should find " + ROW + " problems, got " + found);
					check(helper, lines.stream().anyMatch(l -> l.getString().contains("(" + ROW + ")")),
							"no report header in " + lines);
					int refused = TestCommands.run(level, command, player(level, "CmdStranger").createCommandSourceStack());
					check(helper, refused == 0, "a stranger got a report");
				})
				.thenSucceed();
	}

	/**
	 * Creative cell at (0,1,0), cables at (1,1,0) and (2,1,0), and up to 9 interfaces in the 3x3
	 * square behind them (interfaces pass the network on to each other). Kept small so the
	 * network never reaches a neighbouring test. Returns the first cable.
	 */
	static BlockPos buildRow(GameTestHelper helper, int interfaces) {
		var level = helper.getLevel();
		helper.setBlock(new BlockPos(0, 1, 0), AEBlocks.CREATIVE_ENERGY_CELL.block());
		for (int x = 1; x <= 2; x++) {
			PartHelper.setPart(level, helper.absolutePos(new BlockPos(x, 1, 0)), null, null,
					AEParts.GLASS_CABLE.item(AEColor.TRANSPARENT));
		}
		for (int i = 0; i < interfaces; i++) {
			helper.setBlock(square(i), AEBlocks.INTERFACE.block());
		}
		return new BlockPos(1, 1, 0);
	}

	/** The i-th block of the 3x3 square at x 1..3, z 1..3. */
	private static BlockPos square(int i) {
		return new BlockPos(1 + i % 3, 1, 1 + i / 3);
	}

	static List<Problem> scan(GameTestHelper helper, GridLink link, BlockPos cable) {
		IGrid grid = GridLookup.find(helper.getLevel(), helper.absolutePos(cable));
		check(helper, grid != null, "no grid at the cable");
		return ProblemCollector.scan(helper.getLevel().getServer(), link, grid, ScannerSettings.DEFAULTS).problems();
	}

	static GridLink link(GameTestHelper helper, BlockPos cable) {
		return new GridLink(helper.getLevel().dimension(), helper.absolutePos(cable));
	}

	static long count(List<Problem> problems, ProblemKind kind) {
		return problems.stream().filter(p -> p.box().kind() == kind).count();
	}

	private static ItemStack charged() {
		ItemStack stack = new ItemStack(ScannerContent.scanner.get());
		var item = (NetworkScannerItem) stack.getItem();
		item.injectAEPower(stack, item.getAEMaxPower(stack), Actionable.MODULATE);
		return stack;
	}

	private static double energy(ItemStack stack) {
		return ((NetworkScannerItem) stack.getItem()).getAECurrentPower(stack);
	}

	static ItemStack nuggetPattern(GameTestHelper helper) {
		var level = helper.getLevel();
		ItemStack[] grid = new ItemStack[9];
		Arrays.setAll(grid, i -> new ItemStack(Items.IRON_NUGGET));
		var recipe = level.recipeAccess()
				.getRecipeFor(RecipeType.CRAFTING, CraftingInput.of(3, 3, List.of(grid)), level).orElseThrow();
		return PatternDetailsHelper.encodeCraftingPattern(recipe, grid, new ItemStack(Items.IRON_INGOT), false, false);
	}

	/** The nugget pattern after a data pack removed its recipe. */
	static ItemStack stalePattern(GameTestHelper helper) {
		ItemStack stale = nuggetPattern(helper);
		var encoded = stale.get(AEComponents.ENCODED_CRAFTING_PATTERN);
		stale.set(AEComponents.ENCODED_CRAFTING_PATTERN, new EncodedCraftingPattern(encoded.inputs(),
				encoded.result(), ResourceKey.create(Registries.RECIPE, Identifier.parse("removed_recipe")),
				encoded.canSubstitute(), encoded.canSubstituteFluids()));
		return stale;
	}

	private static FakePlayer player(ServerLevel level, String name) {
		return FakePlayerFactory.get(level, new GameProfile(UUID.nameUUIDFromBytes(name.getBytes()), name));
	}

	private static void check(GameTestHelper helper, boolean condition, String message) {
		helper.assertTrue(condition, Component.literal(message));
	}
}
