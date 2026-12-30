package com.fiw.synapse.neoforge.gametest;

import static com.fiw.synapse.neoforge.gametest.StockKeeperTests.check;

import java.util.List;

import com.fiw.synapse.admin.FeatureToggleManager;
import com.fiw.synapse.core.integration.NetworkMapMath;
import com.fiw.synapse.core.scanner.ProblemKind;
import com.fiw.synapse.core.scanner.ScannerSettings;
import com.fiw.synapse.farming.FarmingContent;
import com.fiw.synapse.grid.GridLink;
import com.fiw.synapse.integration.NetworkMapCollector;
import com.fiw.synapse.ring.MeRingItem;
import com.fiw.synapse.ring.RingActionPayload;
import com.fiw.synapse.ring.RingActionPayload.Action;
import com.fiw.synapse.ring.RingService;
import com.fiw.synapse.scanner.ProblemCollector;
import com.fiw.synapse.security.SecurityStationBlockEntity;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;

import appeng.api.crafting.PatternDetailsHelper;
import appeng.api.ids.AEComponents;
import appeng.api.stacks.AEItemKey;
import appeng.blockentity.crafting.MolecularAssemblerBlockEntity;
import appeng.blockentity.crafting.PatternProviderBlockEntity;
import appeng.core.definitions.AEBlocks;
import appeng.core.definitions.AEItems;
import appeng.core.definitions.AEParts;
import appeng.crafting.pattern.EncodedCraftingPattern;
import appeng.helpers.InventoryAction;
import appeng.parts.reporting.ItemTerminalPart;

/**
 * Admin switches of the features that are not items, and of autocrafting. Every check runs inside
 * one tick and turns the switch back on in {@code finally}: switches are global.
 */
final class FeatureSwitchTests {
	private static final AEItemKey IRON = AEItemKey.of(Items.IRON_INGOT);

	private FeatureSwitchTests() {
	}

	private static void switchedOff(String feature, Runnable checks) {
		try {
			FeatureToggleManager.setEnabled(feature, false);
			checks.run();
		} finally {
			FeatureToggleManager.setEnabled(feature, true);
		}
	}

	/** A Range Card out of an Advanced Card, an ender pearl and a Wireless Booster, in the first three slots. */
	static ItemStack rangeCardPattern(GameTestHelper helper) {
		var level = helper.getLevel();
		ItemStack[] grid = new ItemStack[9];
		java.util.Arrays.fill(grid, ItemStack.EMPTY);
		grid[0] = AEItems.ADVANCED_CARD.stack();
		grid[1] = new ItemStack(Items.ENDER_PEARL);
		grid[2] = AEItems.WIRELESS_BOOSTER.stack();
		var recipe = level.getRecipeManager()
				.getRecipeFor(RecipeType.CRAFTING, CraftingInput.of(3, 3, List.of(grid)), level).orElseThrow();
		return PatternDetailsHelper.encodeCraftingPattern(recipe, grid,
				new ItemStack(FarmingContent.rangeCard.get()), false, false);
	}

	/** An assembler with a pattern of its own, fed by pipes, stops too, and goes on after the switch. */
	static void loneAssemblerStops(GameTestHelper helper) {
		BlockPos pos = new BlockPos(1, 1, 1);
		helper.setBlock(pos, AEBlocks.MOLECULAR_ASSEMBLER.block());
		helper.setBlock(pos.above(), AEBlocks.CREATIVE_ENERGY_CELL.block());
		var assembler = MolecularAssemblerBlockEntity.class.cast(helper.getBlockEntity(pos));
		var slots = assembler.getInternalInventory();
		// Looked up now: a switched-off item has no recipe to encode.
		ItemStack pattern = rangeCardPattern(helper);
		helper.startSequence()
				.thenIdle(SecurityNetwork.BOOT_TICKS)
				.thenExecute(() -> {
					switchedOff("range_card", () -> {
						slots.setItemDirect(slots.size() - 1, pattern);
						slots.setItemDirect(0, AEItems.ADVANCED_CARD.stack());
						slots.setItemDirect(1, new ItemStack(Items.ENDER_PEARL));
						slots.setItemDirect(2, AEItems.WIRELESS_BOOSTER.stack());
						check(helper, assembler.getCurrentPattern() != null, "the pattern is not in its slot");
						check(helper, assembler.getTickingRequest(null).isSleeping(), "it makes a disabled item");
					});
					slots.setItemDirect(1, new ItemStack(Items.ENDER_PEARL, 1));
				})
				.thenWaitUntil(() -> check(helper, slots.getStackInSlot(9).is(FarmingContent.rangeCard.get()),
						"it did not go on"))
				.thenSucceed();
	}

	/** A pattern encoded before the switch was turned off no longer makes the item; other patterns stay. */
	static void autocraftingStops(GameTestHelper helper) {
		ItemTerminalPart terminal = SecurityNetwork.build(helper, AEParts.TERMINAL.get());
		BlockPos provider = SecurityNetwork.CABLE.south();
		helper.setBlock(provider, AEBlocks.PATTERN_PROVIDER.block());
		PatternProviderBlockEntity.class.cast(helper.getBlockEntity(provider)).getLogic().getPatternInv()
				.addItems(rangeCardPattern(helper));
		StockRuleTests.addNuggetPattern(helper, provider);
		AEItemKey made = AEItemKey.of(FarmingContent.rangeCard.get());
		helper.startSequence()
				.thenIdle(SecurityNetwork.BOOT_TICKS)
				.thenExecute(() -> {
					var crafting = SecurityNetwork.grid(helper, terminal).getCraftingService();
					check(helper, crafting.isCraftable(made) && crafting.getCraftables(key -> true).contains(made),
							"the pattern does not work while enabled");
					switchedOff("range_card", () -> {
						check(helper, crafting.getCraftingFor(made).isEmpty() && !crafting.isCraftable(made),
								"a disabled item can still be autocrafted");
						var listed = crafting.getCraftables(key -> true);
						check(helper, !listed.contains(made), "terminals still offer to craft a disabled item");
						check(helper, listed.contains(IRON) && crafting.isCraftable(IRON), "another pattern stopped too");
					});
					check(helper, crafting.isCraftable(made), "autocrafting did not come back");
				})
				.thenSucceed();
	}

	/** A switched-off Stock Keeper no longer unpacks for autocrafting; what it stores can still be taken. */
	static void keeperUnpackingStops(GameTestHelper helper) {
		var keeper = StockKeeperTests.buildNetwork(helper);
		keeper.setRuleItem(0, IRON);
		keeper.store().add(AEItemKey.of(Items.IRON_BLOCK), 3);
		helper.startSequence()
				.thenIdle(StockKeeperTests.BOOT_TICKS)
				.thenExecute(() -> {
					var crafting = StockKeeperTests.grid(helper, keeper).getCraftingService();
					check(helper, crafting.isCraftable(IRON), "the keeper does not unpack while enabled");
					switchedOff("me_stock_keeper", () -> {
						check(helper, crafting.getCraftingFor(IRON).isEmpty() && !crafting.isCraftable(IRON),
								"a switched-off Stock Keeper still unpacks");
						check(helper, !crafting.getCraftables(key -> true).contains(IRON), "ingots are still offered");
						check(helper, StockKeeperTests.stored(helper, keeper, AEItemKey.of(Items.IRON_BLOCK)) == 3,
								"its stored blocks are locked in");
					});
					check(helper, crafting.isCraftable(IRON), "unpacking did not come back");
				})
				.thenSucceed();
	}

	/** Without waypoints and team marks nothing is added, removed or shown; what was saved comes back. */
	static void ringFeaturesStop(GameTestHelper helper) {
		RingRig rig = RingRig.build(helper);
		helper.startSequence().thenIdle(RingRig.BOOT_TICKS).thenExecute(() -> {
			var player = rig.wearer(rig.ring());
			new RingActionPayload(Action.ADD_WAYPOINT, 0, "Home").apply(player);
			RingActionPayload.of(Action.MARK).apply(player);
			var before = RingService.refresh(player);
			check(helper, before.waypoints().size() == 1 && before.marks().size() == 1, "not set up: " + before);
			switchedOff("waypoints", () -> {
				check(helper, RingService.refresh(player).waypoints().isEmpty(), "waypoints still show");
				new RingActionPayload(Action.ADD_WAYPOINT, 0, "Two").apply(player);
				new RingActionPayload(Action.REMOVE_WAYPOINT, 0, "Home").apply(player);
				var saved = MeRingItem.waypoints(RingRig.worn(player));
				check(helper, saved.size() == 1 && saved.getFirst().name().equals("Home"), "the ring now has " + saved);
			});
			switchedOff("team_marks", () -> {
				check(helper, RingService.refresh(player).marks().isEmpty(), "team marks still show");
				RingActionPayload.of(Action.MARK).apply(player);
			});
			check(helper, RingService.refresh(player).equals(before), "not the same as before the switches");
		}).thenSucceed();
	}

	/** The map markers and the intrusion alert each stop on their own; the problem count stays. */
	static void mapAndAlertStop(GameTestHelper helper) {
		ItemTerminalPart terminal = SecurityNetwork.build(helper, AEParts.TERMINAL.get());
		ServerPlayer owner = SecurityNetwork.player(helper, "Owner");
		ServerPlayer stranger = SecurityNetwork.player(helper, "Stranger");
		SecurityNetwork.station(helper, SecurityNetwork.STATION, owner);
		helper.startSequence()
				.thenIdle(SecurityNetwork.BOOT_TICKS)
				.thenExecute(() -> {
					var grid = SecurityNetwork.grid(helper, terminal);
					BlockPos at = helper.absolutePos(SecurityNetwork.STATION);
					owner.setPos(at.getX(), at.getY(), at.getZ());
					stranger.setPos(at.getX() + 3, at.getY(), at.getZ());
					var points = List.of(new NetworkMapMath.Pos3(at.getX(), at.getY(), at.getZ()));
					ItemStack ring = ItemStack.EMPTY;
					check(helper, !NetworkMapCollector.collect(owner, grid, ring).markers().isEmpty(), "no markers");
					check(helper, NetworkMapCollector.detectIntrusion(List.of(stranger), grid, points) != null, "no alert");
					switchedOff("network_map", () -> {
						var map = NetworkMapCollector.collect(owner, grid, ring);
						check(helper, map.active() && map.markers().isEmpty(), "markers still sent: " + map.markers());
						check(helper, NetworkMapCollector.detectIntrusion(List.of(stranger), grid, points) != null,
								"the map switch also stopped the alert");
					});
					switchedOff("intrusion_alert", () -> {
						check(helper, NetworkMapCollector.detectIntrusion(List.of(stranger), grid, points) == null,
								"the alert still goes off");
						check(helper, !NetworkMapCollector.collect(owner, grid, ring).markers().isEmpty(),
								"the alert switch also stopped the map");
					});
				})
				.thenSucceed();
	}

	/** Nothing new is logged while the access log is off; the guard and the old lines stay. */
	static void accessLogStops(GameTestHelper helper) {
		ItemTerminalPart terminal = SecurityNetwork.build(helper, AEParts.TERMINAL.get());
		ServerPlayer owner = SecurityNetwork.player(helper, "Owner");
		SecurityStationBlockEntity station = SecurityNetwork.station(helper, SecurityNetwork.STATION, owner);
		helper.startSequence()
				.thenIdle(SecurityNetwork.BOOT_TICKS)
				.thenExecute(() -> {
					SecurityNetwork.insert(helper, terminal, IRON, 200);
					var menu = new SecurityTests.TestMenu(owner, terminal);
					menu.broadcastChanges();
					menu.click(owner, IRON, InventoryAction.SHIFT_CLICK);
					check(helper, logged(station) == 64, "logged " + logged(station));
					switchedOff("access_log", () -> {
						menu.click(owner, IRON, InventoryAction.SHIFT_CLICK);
						check(helper, owner.getInventory().countItem(Items.IRON_INGOT) == 128, "the take was refused");
						check(helper, logged(station) == 64, "still logging: " + logged(station));
						check(helper, station.status() == SecurityStationBlockEntity.Status.GUARDING, "stopped guarding");
					});
					menu.click(owner, IRON, InventoryAction.SHIFT_CLICK);
					check(helper, logged(station) == 128, "logging did not come back: " + logged(station));
				})
				.thenSucceed();
	}

	private static long logged(SecurityStationBlockEntity station) {
		return station.log().lines().stream().mapToLong(line -> line.amount()).sum();
	}

	/** The scanner stops listing broken patterns, and lists them again when switched back on. */
	static void patternCheckStops(GameTestHelper helper) {
		ItemTerminalPart terminal = SecurityNetwork.build(helper, AEParts.TERMINAL.get());
		BlockPos provider = SecurityNetwork.CABLE.south();
		helper.setBlock(provider, AEBlocks.PATTERN_PROVIDER.block());
		StockRuleTests.addNuggetPattern(helper, provider);
		var patterns = PatternProviderBlockEntity.class.cast(helper.getBlockEntity(provider)).getLogic().getPatternInv();
		ItemStack stale = patterns.getStackInSlot(0).copy();
		var encoded = stale.get(AEComponents.ENCODED_CRAFTING_PATTERN);
		stale.set(AEComponents.ENCODED_CRAFTING_PATTERN, new EncodedCraftingPattern(encoded.inputs(), encoded.result(),
				ResourceLocation.parse("removed_recipe"), encoded.canSubstitute(),
				encoded.canSubstituteFluids()));
		patterns.setItemDirect(0, stale);
		helper.startSequence()
				.thenIdle(SecurityNetwork.BOOT_TICKS)
				.thenExecute(() -> {
					check(helper, findsBroken(helper, terminal, SecurityNetwork.CABLE), "the broken pattern was not found");
					switchedOff("broken_pattern_check", () -> check(helper, !findsBroken(helper, terminal, SecurityNetwork.DRIVE),
							"broken patterns still listed"));
					check(helper, findsBroken(helper, terminal, provider), "the check did not come back");
				})
				.thenSucceed();
	}

	/** Scans from a device of the network; each device keeps its own result for the rest of the tick. */
	private static boolean findsBroken(GameTestHelper helper, ItemTerminalPart terminal, BlockPos device) {
		GridLink link = new GridLink(helper.getLevel().dimension(), helper.absolutePos(device));
		return ProblemCollector.scan(helper.getLevel().getServer(), link, SecurityNetwork.grid(helper, terminal),
				ScannerSettings.DEFAULTS).problems().stream()
				.anyMatch(problem -> problem.box().kind() == ProblemKind.BROKEN_PATTERN);
	}
}
