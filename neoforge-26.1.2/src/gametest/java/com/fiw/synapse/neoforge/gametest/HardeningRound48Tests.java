package com.fiw.synapse.neoforge.gametest;

import static com.fiw.synapse.neoforge.gametest.AutomationNetwork.check;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;

import com.fiw.synapse.bus.BusContent;
import com.fiw.synapse.bus.RuleImportBusPart;
import com.fiw.synapse.core.scanner.ProblemKind;
import com.fiw.synapse.core.security.LogEntry;
import com.fiw.synapse.farming.FarmingContent;
import com.fiw.synapse.grid.GridLink;
import com.fiw.synapse.security.SecurityStationBlockEntity;
import com.fiw.synapse.tooltip.HarvestPlaneTooltipProvider;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.NonNullList;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.AttachedStemBlock;
import net.minecraft.world.level.block.Blocks;

import appeng.api.parts.IPartItem;
import appeng.api.parts.PartHelper;
import appeng.api.stacks.AEItemKey;
import appeng.blockentity.storage.DriveBlockEntity;
import appeng.core.definitions.AEItems;
import appeng.core.definitions.AEParts;
import appeng.core.network.serverbound.FillCraftingGridFromRecipePacket;
import appeng.helpers.InventoryAction;
import appeng.helpers.patternprovider.PatternProviderLogicHost;
import appeng.menu.SlotSemantics;
import appeng.menu.me.items.CraftingTermMenu;
import appeng.menu.slot.CraftingTermSlot;
import appeng.parts.reporting.CraftingTerminalPart;

/** Hardening round 48: what the documentation promises of the access log and the Network Scanner. */
final class HardeningRound48Tests {
	private static final AEItemKey LOG = AEItemKey.of(Items.OAK_LOG);
	private static final AEItemKey IRON = AEItemKey.of(Items.IRON_INGOT);

	/** Crafting by hand in a Crafting Terminal takes the next ingredients from the network. */
	static void craftingGridRefillIsLogged(GameTestHelper helper) {
		inCraftingTerminal(helper, (menu, station) -> {
			menu.getCraftingMatrix().setItemDirect(0, new ItemStack(Items.OAK_LOG));
			menu.slotsChanged(menu.getCraftingMatrix().toContainer());
			var output = (CraftingTermSlot) menu.getSlots(SlotSemantics.CRAFTING_RESULT).getFirst();
			output.doClick(InventoryAction.CRAFT_ITEM, (ServerPlayer) menu.getPlayer());
			check(helper, menu.getCarried().is(Items.OAK_PLANKS), "crafted " + menu.getCarried());
			check(helper, menu.getCraftingMatrix().getStackInSlot(0).is(Items.OAK_LOG), "the grid was not filled again");
			expect(helper, station, LogEntry.Action.TAKE, LOG);
		});
	}

	/** A recipe picked in JEI or the like fills the grid from the network and puts back what was in it. */
	static void recipeFillIsLogged(GameTestHelper helper) {
		inCraftingTerminal(helper, (menu, station) -> {
			menu.getCraftingMatrix().setItemDirect(0, new ItemStack(Items.IRON_INGOT));
			var recipe = ResourceKey.create(Registries.RECIPE, Identifier.withDefaultNamespace("oak_planks"));
			new FillCraftingGridFromRecipePacket(recipe, NonNullList.withSize(9, ItemStack.EMPTY), false)
					.handleOnServer((ServerPlayer) menu.getPlayer());
			check(helper, menu.getCraftingMatrix().getStackInSlot(0).is(Items.OAK_LOG), "the grid was not filled");
			expect(helper, station, LogEntry.Action.INSERT, IRON);
			expect(helper, station, LogEntry.Action.TAKE, LOG);
		});
	}

	@SuppressWarnings("unchecked")
	private static void inCraftingTerminal(GameTestHelper helper,
			BiConsumer<CraftingTermMenu, SecurityStationBlockEntity> use) {
		CraftingTerminalPart terminal = SecurityNetwork.build(helper,
				(IPartItem<CraftingTerminalPart>) AEParts.CRAFTING_TERMINAL.get());
		ServerPlayer owner = SecurityNetwork.player(helper, "OwnerCrafts");
		SecurityStationBlockEntity station = SecurityNetwork.station(helper, SecurityNetwork.STATION, owner);
		helper.startSequence()
				.thenIdle(SecurityNetwork.BOOT_TICKS)
				.thenExecute(() -> SecurityNetwork.insert(helper, terminal, LOG, 100))
				.thenIdle(2)
				.thenExecute(() -> {
					var menu = new CraftingTermMenu(1, owner.getInventory(), terminal);
					owner.containerMenu = menu;
					menu.broadcastChanges();
					use.accept(menu, station);
					owner.containerMenu = owner.inventoryMenu;
				})
				.thenSucceed();
	}

	/** Exactly one line for the one item: a second one would come from the network's own door. */
	private static void expect(GameTestHelper helper, SecurityStationBlockEntity station, LogEntry.Action action,
			AEItemKey what) {
		var lines = station.log().lines().stream().filter(line -> line.key().equals(what)).toList();
		check(helper, lines.size() == 1 && lines.getFirst().action() == action && lines.getFirst().amount() == 1,
				action + " of " + what + " logged as " + lines + ", all: " + station.log().lines());
	}

	/** Two pattern providers on one cable: each one's broken patterns are named. */
	static void everyProviderOfACableIsNamed(GameTestHelper helper) {
		PatternProviderLogicHost[] providers = twoProviders(helper);
		providers[0].getLogic().getPatternInv().addItems(ScannerTests.stalePattern(helper));
		providers[1].getLogic().getPatternInv().addItems(ScannerTests.stalePattern(helper));
		providers[1].getLogic().getPatternInv().addItems(ScannerTests.nuggetPattern(helper));
		GridLink link = ScannerTests.link(helper, SecurityNetwork.CABLE);
		helper.startSequence()
				.thenIdle(SecurityNetwork.BOOT_TICKS)
				.thenExecute(() -> {
					List<String> details = ScannerTests.scan(helper, link, SecurityNetwork.CABLE).stream()
							.filter(p -> p.box().kind() == ProblemKind.BROKEN_PATTERN)
							.map(p -> p.detail().getString()).toList();
					check(helper, details.size() == 2 && details.stream().anyMatch(text -> text.contains("1 of 1"))
							&& details.stream().anyMatch(text -> text.contains("1 of 2")), "reported " + details);
				})
				.thenSucceed();
	}

	/**
	 * Two buses on one cable that wait in turns are not one bus that waits all the time. The first gives its
	 * items up as the second starts, so some bus of the cable waits for longer than the stuck time.
	 */
	static void busesOfACableWaitForThemselves(GameTestHelper helper) {
		RuleImportBusPart first = BusNetwork.build(helper, BusContent.importBus.get());
		BlockPos cable = helper.absolutePos(BusNetwork.BUS);
		RuleImportBusPart second = PartHelper.setPart(helper.getLevel(), cable, Direction.UP, null,
				BusContent.importBus.get());
		GridLink link = ScannerTests.link(helper, BusNetwork.BUS);
		List<String> reported = new ArrayList<>();
		Runnable look = () -> ScannerStuckTests.scan(helper, BusNetwork.BUS, link).stream()
				.filter(p -> p.box().kind() == ProblemKind.BUS_STUCK).forEach(p -> reported.add(p.detail().getString()));
		helper.startSequence()
				.thenIdle(BusNetwork.BOOT_TICKS)
				.thenExecute(() -> block(first))
				.thenExecuteFor(28, look)
				.thenExecute(() -> {
					block(second);
					first.setBoundEnabled(false);
					first.tickingRequest(first.getGridNode(), 1);
					check(helper, !first.isHoldingBack(), "the first bus kept its items");
				})
				.thenExecuteFor(28, look)
				.thenExecute(() -> check(helper, !first.isHoldingBack() && second.isHoldingBack() && reported.isEmpty(),
						"reported " + reported))
				.thenExecuteFor(28, look)
				.thenExecute(() -> check(helper, !reported.isEmpty(), "the bus that kept waiting was not reported"))
				.thenSucceed();
	}

	/** No drive has the priority the bus asks for, so what it holds stays in it. */
	private static void block(RuleImportBusPart bus) {
		bus.setPriority(5);
		bus.setBoundEnabled(true);
		bus.holdBack(IRON, 54);
	}

	private static PatternProviderLogicHost[] twoProviders(GameTestHelper helper) {
		SecurityNetwork.build(helper, AEParts.TERMINAL.get());
		BlockPos cable = helper.absolutePos(SecurityNetwork.CABLE);
		return new PatternProviderLogicHost[] {
				PartHelper.setPart(helper.getLevel(), cable, Direction.UP, null, AEParts.PATTERN_PROVIDER.get()),
				PartHelper.setPart(helper.getLevel(), cable, Direction.SOUTH, null, AEParts.PATTERN_PROVIDER.get()) };
	}

	/** A ripe melon and no room for it: the plane's Jade line says so until there is room. */
	static void fullNetworkShowsOnThePlane(GameTestHelper helper) {
		BlockPos cable = new BlockPos(2, 3, 2);
		FarmingTestRig rig = new FarmingTestRig(helper, cable, Direction.DOWN, false);
		rig.install(FarmingContent.cropHarvesterModule.get(), 1);
		rig.set(3, 1, 2, FarmingTestRig.farmland());
		rig.set(2, 1, 2, Blocks.STONE);
		rig.set(2, 2, 2, Blocks.MELON);
		rig.set(3, 2, 2, Blocks.ATTACHED_MELON_STEM.defaultBlockState()
				.setValue(AttachedStemBlock.FACING, Direction.WEST));
		var player = helper.makeMockPlayer(GameType.SURVIVAL);
		String full = Component.translatable("tooltip.applied_synapse.plane.stuck_room").getString();
		helper.startSequence()
				.thenIdle(SecurityNetwork.BOOT_TICKS)
				.thenExecute(() -> {
					rig.expect(2, 2, 2, Blocks.MELON);
					var lines = TooltipTests.render(new HarvestPlaneTooltipProvider(), player, rig.plane);
					check(helper, lines.contains(full), "with a full network Jade shows " + lines);
					helper.getBlockEntity(cable.above(), DriveBlockEntity.class).getInternalInventory()
							.setItemDirect(0, AEItems.ITEM_CELL_64K.stack());
				})
				.thenWaitUntil(() -> rig.expect(2, 2, 2, Blocks.AIR))
				.thenExecute(() -> {
					var lines = TooltipTests.render(new HarvestPlaneTooltipProvider(), player, rig.plane);
					check(helper, !lines.isEmpty() && !lines.contains(full), "after the harvest Jade shows " + lines);
				})
				.thenSucceed();
	}

	private HardeningRound48Tests() {
	}
}
