package com.fiw.synapse.neoforge.gametest;

import static com.fiw.synapse.neoforge.gametest.StockKeeperTests.check;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import com.fiw.synapse.AppliedSynapse;
import com.fiw.synapse.community.CommunityContent;
import com.fiw.synapse.community.CommunityLogMenu;
import com.fiw.synapse.community.CommunityTerminalMenu;
import com.fiw.synapse.community.CommunityTerminalPart;
import com.fiw.synapse.core.scanner.ProblemKind;
import com.fiw.synapse.core.scanner.ScannerSettings;
import com.fiw.synapse.core.security.DailyLimits;
import com.fiw.synapse.crafting.queue.CraftingQueueBlockEntity;
import com.fiw.synapse.crafting.queue.QueueFallback;
import com.fiw.synapse.farming.FarmingContent;
import com.fiw.synapse.farming.HarvestPlanePart;
import com.fiw.synapse.grid.GridLink;
import com.fiw.synapse.grid.GridLookup;
import com.fiw.synapse.holo.HoloContent;
import com.fiw.synapse.holo.HoloTerminalBlockEntity;
import com.fiw.synapse.pylon.PylonContent;
import com.fiw.synapse.scanner.ProblemCollector;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Nameable;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

import appeng.api.config.Actionable;
import appeng.api.config.CpuSelectionMode;
import appeng.api.config.Settings;
import appeng.api.crafting.PatternDetailsHelper;
import appeng.api.ids.AEComponents;
import appeng.api.networking.IGrid;
import appeng.api.networking.crafting.ICraftingCPU;
import appeng.api.networking.crafting.ICraftingPlan;
import appeng.api.networking.security.IActionSource;
import appeng.api.parts.IPartItem;
import appeng.api.parts.PartHelper;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.GenericStack;
import appeng.api.stacks.KeyCounter;
import appeng.api.util.AEColor;
import appeng.blockentity.crafting.PatternProviderBlockEntity;
import appeng.blockentity.networking.EnergyCellBlockEntity;
import appeng.blockentity.storage.DriveBlockEntity;
import appeng.core.definitions.AEBlocks;
import appeng.core.definitions.AEItems;
import appeng.core.definitions.AEParts;
import appeng.crafting.pattern.EncodedCraftingPattern;
import appeng.helpers.InventoryAction;
import appeng.me.cluster.implementations.CraftingCPUCluster;

/** Hardening round 16: gaps against DOCUMENTATION.md. */
final class HardeningDocGapsTests {
	private static final int BOOT_TICKS = 60;
	private static final AEItemKey IRON = AEItemKey.of(Items.IRON_INGOT);
	private static final AEItemKey STONE = AEItemKey.of(Items.STONE);
	private static final AEItemKey COBBLE = AEItemKey.of(Items.COBBLESTONE);
	private static final AEItemKey TORCH_SEED = AEItemKey.of(Items.TORCHFLOWER_SEEDS);

	private HardeningDocGapsTests() {
	}

	/**
	 * QueueFallback must NOT offer to queue a job when the only CPUs on the network are
	 * PLAYER_ONLY, because QueueDispatcher skips PLAYER_ONLY CPUs and would trap the job forever.
	 */
	static void queuePlayerOnlyCpuNotTrapped(GameTestHelper helper) {
		CraftingQueueBlockEntity queue = CraftingQueueTests.buildNetwork(helper);
		var player = helper.makeMockPlayer(GameType.SURVIVAL);
		helper.startSequence()
				.thenIdle(BOOT_TICKS)
				.thenExecute(() -> {
					IGrid grid = CraftingQueueTests.activeGrid(helper, queue);
					grid.getStorageService().getInventory().insert(COBBLE, 32, Actionable.MODULATE,
							IActionSource.empty());
					ICraftingCPU cpu = grid.getCraftingService().getCpus().iterator().next();
					((CraftingCPUCluster) cpu).getConfigManager()
							.putSetting(Settings.CPU_SELECTION_MODE, CpuSelectionMode.PLAYER_ONLY);
					// Oversized plan on a free PLAYER_ONLY CPU: no machine-usable CPU exists.
					check(helper, QueueFallback.queueFor(grid, player, fakePlan(100_000)) == null,
							"offered to queue when only a PLAYER_ONLY CPU exists (oversized)");
					// Now occupy the PLAYER_ONLY CPU by temporarily starting a job while ANY, then switching back.
					((CraftingCPUCluster) cpu).getConfigManager()
							.putSetting(Settings.CPU_SELECTION_MODE, CpuSelectionMode.ANY);
					check(helper, queue.enqueue(STONE, 1), "job 1 refused");
				})
				.thenWaitUntil(() -> check(helper, queue.cpus().busy() == 1, "job 1 did not start"))
				.thenExecute(() -> {
					IGrid grid = CraftingQueueTests.activeGrid(helper, queue);
					ICraftingCPU cpu = grid.getCraftingService().getCpus().iterator().next();
					// While ANY and busy, fallback MUST offer the queue.
					check(helper, QueueFallback.queueFor(grid, player, fakePlan(10)) == queue,
							"did not offer queue while ANY CPU is busy");
					// While PLAYER_ONLY and busy, fallback MUST NOT trap the job in the queue.
					((CraftingCPUCluster) cpu).getConfigManager()
							.putSetting(Settings.CPU_SELECTION_MODE, CpuSelectionMode.PLAYER_ONLY);
					check(helper, QueueFallback.queueFor(grid, player, fakePlan(10)) == null,
							"offered to queue while only a PLAYER_ONLY CPU is busy");
				})
				.thenSucceed();
	}

	/**
	 * Broken pattern check must list the broken encoded pattern recipe ids, not only the count.
	 */
	static void scannerListsBrokenPatternRecipes(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		helper.setBlock(new BlockPos(0, 1, 0), AEBlocks.CREATIVE_ENERGY_CELL.block());
		BlockPos cable = helper.absolutePos(new BlockPos(1, 1, 0));
		PartHelper.setPart(level, cable, null, null, AEParts.GLASS_CABLE.item(AEColor.TRANSPARENT));
		BlockPos providerPos = new BlockPos(1, 1, 1);
		helper.setBlock(providerPos, AEBlocks.PATTERN_PROVIDER.block());

		ItemStack valid = nuggetPattern(level);
		ItemStack bad1 = withRecipe(valid, ResourceLocation.parse("minecraft:removed_recipe_alpha"));
		ItemStack bad2 = withRecipe(valid, AppliedSynapse.id("removed_recipe_beta"));
		var inv = PatternProviderBlockEntity.class.cast(helper.getBlockEntity(providerPos)).getLogic().getPatternInv();
		inv.addItems(valid);
		inv.addItems(bad1);
		inv.addItems(bad2);

		GridLink link = new GridLink(level.dimension(), cable);
		helper.startSequence()
				.thenIdle(BOOT_TICKS)
				.thenExecute(() -> {
					IGrid grid = GridLookup.find(level, cable);
					check(helper, grid != null, "no grid");
					var broken = ProblemCollector.scan(level.getServer(), link, grid, ScannerSettings.DEFAULTS)
							.problems().stream().filter(p -> p.box().kind() == ProblemKind.BROKEN_PATTERN).toList();
					check(helper, broken.size() == 1, "expected 1 broken provider, got " + broken);
					String detail = broken.getFirst().detail().getString();
					check(helper, detail.contains("2 of 3"), "expected '2 of 3' in detail: " + detail);
					check(helper, detail.contains("minecraft:removed_recipe_alpha"),
							"missing first broken recipe id in detail: " + detail);
					check(helper, !detail.contains("%s"), "detail left a gap: " + detail);
					check(helper, detail.contains("applied_synapse:removed_recipe_beta"),
							"missing second broken recipe id in detail: " + detail);
				})
				.thenSucceed();
	}

	/**
	 * With the Replant Module on a crop that drops no seeds (torchflower), the Harvesting Plane must
	 * wait until the network has enough AE for breaking, storing the drop AND extracting the seed,
	 * instead of breaking the crop and failing to replant.
	 */
	static void harvestReplantPowerBudget(GameTestHelper helper) {
		BlockPos cable = new BlockPos(2, 3, 2);
		helper.setBlock(cable.above(), AEBlocks.DRIVE.block());
		helper.setBlock(cable.above(2), AEBlocks.ENERGY_CELL.block());
		DriveBlockEntity.class.cast(helper.getBlockEntity(cable.above()))
				.getInternalInventory().setItemDirect(0, AEItems.ITEM_CELL_64K.stack());
		EnergyCellBlockEntity cell = EnergyCellBlockEntity.class.cast(helper.getBlockEntity(cable.above(2)));
		cell.injectAEPower(10_000, Actionable.MODULATE);

		BlockPos absCable = helper.absolutePos(cable);
		PartHelper.setPart(helper.getLevel(), absCable, null, null, AEParts.GLASS_CABLE.item(AEColor.TRANSPARENT));
		HarvestPlanePart plane = PartHelper.setPart(helper.getLevel(), absCable, Direction.DOWN, null,
				FarmingContent.plane.get());
		helper.setBlock(new BlockPos(2, 1, 2), FarmingTestRig.farmland());
		helper.setBlock(new BlockPos(2, 2, 2), Blocks.TORCHFLOWER);
		helper.setBlock(new BlockPos(1, 2, 2), Blocks.GLOWSTONE);

		helper.startSequence()
				.thenIdle(BOOT_TICKS)
				.thenExecute(() -> {
					IGrid grid = plane.getMainNode().getGrid();
					check(helper, grid != null && plane.isActive(), "plane not active");
					grid.getStorageService().getInventory().insert(TORCH_SEED, 1, Actionable.MODULATE,
							IActionSource.empty());
					plane.getUpgrades().addItems(new ItemStack(FarmingContent.cropHarvesterModule.get()));
					plane.getUpgrades().addItems(new ItemStack(FarmingContent.replantModule.get()));
					plane.getUpgrades().addItems(AEItems.SPEED_CARD.stack(4));

					// Cost with 4 Speed Cards: break = 8 * (1 + 4) = 40 AE, insert 1 torchflower = 1 AE,
					// extract 1 seed from ME = 1 AE -> needs 42 AE total. Give only 41.2 AE: MUST WAIT!
					double current = cell.getAECurrentPower();
					cell.extractAEPower(current - 41.2, Actionable.MODULATE, appeng.api.config.PowerMultiplier.CONFIG);
					plane.tickingRequest(plane.getMainNode().getNode(), 200);
					check(helper, helper.getBlockState(new BlockPos(2, 2, 2)).is(Blocks.TORCHFLOWER),
							"plane broke torchflower without enough power to extract its replant seed: "
									+ helper.getBlockState(new BlockPos(2, 2, 2)));

					// Give enough power for break + insert + extract seed: must now harvest AND replant.
					cell.injectAEPower(50, Actionable.MODULATE);
					plane.tickingRequest(plane.getMainNode().getNode(), 200);
					check(helper, helper.getBlockState(new BlockPos(2, 2, 2)).is(Blocks.TORCHFLOWER_CROP),
							"plane did not replant torchflower once power was available: "
									+ helper.getBlockState(new BlockPos(2, 2, 2)));
					check(helper, grid.getStorageService().getInventory().getAvailableStacks()
							.get(AEItemKey.of(Items.TORCHFLOWER)) == 1, "torchflower drop missing");
					check(helper, grid.getStorageService().getInventory().getAvailableStacks()
							.get(TORCH_SEED) == 0, "seed was not consumed from ME");
				})
				.thenSucceed();
	}

	/**
	 * Anvil custom names are exposed on HoloTerminalBlockEntity (via Nameable for AE2's
	 * MEStorageMenu title) and shown in ChargingPylonBlock's right-click status message.
	 */
	static void holoAndPylonAnvilNames(GameTestHelper helper) {
		BlockPos holoPos = new BlockPos(1, 1, 1);
		BlockPos pylonPos = new BlockPos(3, 1, 1);
		helper.setBlock(holoPos, HoloContent.block.get());
		helper.setBlock(pylonPos, PylonContent.block.get());

		Component holoName = Component.literal("Base Holo");
		Component pylonName = Component.literal("East Pylon");
		HoloTerminalBlockEntity holo = HoloTerminalBlockEntity.class.cast(helper.getBlockEntity(holoPos));
		ItemStack holoItem = new ItemStack(HoloContent.block.get());
		holoItem.set(DataComponents.CUSTOM_NAME, holoName);
		holo.applyComponentsFromItemStack(holoItem);

		var pylon = com.fiw.synapse.pylon.ChargingPylonBlockEntity.class.cast(helper.getBlockEntity(pylonPos));
		ItemStack pylonItem = new ItemStack(PylonContent.block.get());
		pylonItem.set(DataComponents.CUSTOM_NAME, pylonName);
		pylon.applyComponentsFromItemStack(pylonItem);

		net.minecraft.world.level.block.entity.BlockEntity holoBe = holo;
		check(helper, holoBe instanceof Nameable nameable && nameable.hasCustomName()
				&& holoName.equals(nameable.getCustomName()),
				"HoloTerminalBlockEntity does not expose its custom name via Nameable");

		List<Component> overlay = new ArrayList<>();
		var clicker = new net.neoforged.neoforge.common.util.FakePlayer(helper.getLevel(),
				new com.mojang.authlib.GameProfile(java.util.UUID.nameUUIDFromBytes("PylonClicker".getBytes()),
						"PylonClicker")) {
			@Override
			public void displayClientMessage(Component message, boolean actionBar) {
				overlay.add(message);
			}
		};
		BlockPos absPylon = helper.absolutePos(pylonPos);
		helper.getBlockState(pylonPos).useWithoutItem(helper.getLevel(), clicker,
				new BlockHitResult(Vec3.atCenterOf(absPylon), Direction.UP, absPylon, false));
		check(helper, overlay.size() == 1 && overlay.getFirst().getString().contains("East Pylon"),
				"Charging Pylon status message ignored custom name: " + overlay);
		helper.succeed();
	}

	/**
	 * When a Community Terminal has only a per-item limit (total = 0), CommunityLogMenu still syncs
	 * today's taken count and the limit_item message displays both taken and perItem.
	 */
	@SuppressWarnings("unchecked")
	static void communityPerItemUsageMessage(GameTestHelper helper) {
		BlockPos cell = new BlockPos(0, 1, 1);
		BlockPos drivePos = new BlockPos(1, 1, 1);
		BlockPos cablePos = new BlockPos(2, 1, 1);
		helper.setBlock(cell, AEBlocks.CREATIVE_ENERGY_CELL.block());
		helper.setBlock(drivePos, AEBlocks.DRIVE.block());
		DriveBlockEntity.class.cast(helper.getBlockEntity(drivePos)).getInternalInventory()
				.setItemDirect(0, AEItems.ITEM_CELL_64K.stack());
		var owner = new MenuGuardTests.Viewer(helper, "CommLimitOwner");
		var guest = new MenuGuardTests.Viewer(helper, "CommLimitGuest");
		BlockPos absCable = helper.absolutePos(cablePos);
		PartHelper.setPart(helper.getLevel(), absCable, null, owner, AEParts.GLASS_CABLE.item(AEColor.TRANSPARENT));
		CommunityTerminalPart terminal = PartHelper.setPart(helper.getLevel(), absCable, Direction.UP, owner,
				(IPartItem<CommunityTerminalPart>) CommunityContent.item.get());
		guest.setPos(Vec3.atCenterOf(absCable).add(0, 1, 0));

		helper.startSequence()
				.thenIdle(BOOT_TICKS)
				.thenExecute(() -> {
					terminal.publicConfig().setStack(0, new GenericStack(IRON, 1));
					terminal.setLimits(new DailyLimits.Limits(10, 0));
					terminal.getMainNode().getGrid().getStorageService().getInventory()
							.insert(IRON, 32, Actionable.MODULATE, IActionSource.empty());
					var termMenu = new GuestTerminalMenu(guest, terminal);
					termMenu.take(guest, IRON);
					check(helper, terminal.takenToday(guest) == 10,
							"expected guest to take 10 iron (per-item cap), got " + terminal.takenToday(guest));
					var logMenu = new CommunityLogMenu(CommunityContent.logMenu.get(), 2, guest.getInventory(),
							terminal);
					logMenu.broadcastChanges();
					check(helper, logMenu.view.limited() && logMenu.view.total() == 0 && logMenu.view.perItem() == 10
							&& logMenu.view.taken() == 10, "unexpected log view: " + logMenu.view);
					String formatted = Component.translatable("gui.applied_synapse.community_terminal.limit_item",
							4L, 10L).getString();
					check(helper, formatted.contains("4") && formatted.contains("10"),
							"limit_item must display both taken (4) and per-item limit (10), got: " + formatted);
				})
				.thenSucceed();
	}

	private static ItemStack nuggetPattern(ServerLevel level) {
		ItemStack[] grid = new ItemStack[9];
		Arrays.setAll(grid, i -> new ItemStack(Items.IRON_NUGGET));
		var recipe = level.getRecipeManager()
				.getRecipeFor(RecipeType.CRAFTING, CraftingInput.of(3, 3, List.of(grid)), level).orElseThrow();
		return PatternDetailsHelper.encodeCraftingPattern(recipe, grid, new ItemStack(Items.IRON_INGOT), false, false);
	}

	private static ItemStack withRecipe(ItemStack base, ResourceLocation recipeId) {
		ItemStack copy = base.copy();
		var encoded = copy.get(AEComponents.ENCODED_CRAFTING_PATTERN);
		copy.set(AEComponents.ENCODED_CRAFTING_PATTERN, new EncodedCraftingPattern(encoded.inputs(),
				encoded.result(), recipeId,
				encoded.canSubstitute(), encoded.canSubstituteFluids()));
		return copy;
	}

	private static ICraftingPlan fakePlan(long bytes) {
		return new ICraftingPlan() {
			@Override
			public GenericStack finalOutput() {
				return new GenericStack(STONE, 1);
			}

			@Override
			public long bytes() {
				return bytes;
			}

			@Override
			public boolean simulation() {
				return false;
			}

			@Override
			public boolean multiplePaths() {
				return false;
			}

			@Override
			public KeyCounter usedItems() {
				return new KeyCounter();
			}

			@Override
			public KeyCounter emittedItems() {
				return new KeyCounter();
			}

			@Override
			public KeyCounter missingItems() {
				return new KeyCounter();
			}

			@Override
			public java.util.Map<appeng.api.crafting.IPatternDetails, Long> patternTimes() {
				return java.util.Map.of();
			}
		};
	}

	private static final class GuestTerminalMenu extends CommunityTerminalMenu {
		GuestTerminalMenu(net.minecraft.server.level.ServerPlayer player, CommunityTerminalPart part) {
			super(CommunityContent.menu.get(), 1, player.getInventory(), part);
			broadcastChanges();
		}

		void take(net.minecraft.server.level.ServerPlayer player, AEItemKey key) {
			handleNetworkInteraction(player, key, InventoryAction.SHIFT_CLICK);
		}
	}
}
