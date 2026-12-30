package com.fiw.synapse.neoforge.gametest;

import static com.fiw.synapse.neoforge.gametest.StockKeeperTests.BOOT_TICKS;
import static com.fiw.synapse.neoforge.gametest.StockKeeperTests.buildNetwork;
import static com.fiw.synapse.neoforge.gametest.StockKeeperTests.check;
import static com.fiw.synapse.neoforge.gametest.StockKeeperTests.grid;

import java.util.ArrayList;
import java.util.List;

import com.fiw.synapse.bus.BusContent;
import com.fiw.synapse.bus.RuleImportBusPart;
import com.fiw.synapse.core.filter.Rule;
import com.fiw.synapse.core.filter.RuleKind;
import com.fiw.synapse.stock.StockContent;
import com.fiw.synapse.stock.StockKeeperBlockEntity;
import com.fiw.synapse.tooltip.RuleBusTooltipProvider;
import com.fiw.synapse.tooltip.StockKeeperTooltipProvider;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import appeng.api.config.Actionable;
import appeng.api.integrations.igtooltip.TooltipBuilder;
import appeng.api.integrations.igtooltip.TooltipContext;
import appeng.api.integrations.igtooltip.providers.BodyProvider;
import appeng.api.integrations.igtooltip.providers.ServerDataProvider;
import appeng.api.networking.security.IActionSource;
import appeng.api.parts.PartHelper;
import appeng.api.stacks.AEItemKey;
import appeng.api.util.AEColor;
import appeng.blockentity.storage.DriveBlockEntity;
import appeng.core.definitions.AEBlocks;
import appeng.core.definitions.AEItems;
import appeng.core.definitions.AEParts;

/**
 * Hardening round 24: Jade/igtooltip accuracy on Stock Keeper (crafting vs full outbox) and Rule
 * Import Bus (network refusal), plus wrench-dismantling a Stock Keeper collecting its Speed Cards
 * directly into the player's inventory.
 */
final class HardeningRound24TooltipWrenchTests {
	private HardeningRound24TooltipWrenchTests() {
	}

	/**
	 * A Stock Keeper performing a normal built-in compression craft must NOT report
	 * "Stuck: network storage full" in its Jade tooltip; only a full outbox (>= 4096) does.
	 */
	static void stockKeeperTooltipNotStuckWhileCrafting(GameTestHelper helper) {
		StockKeeperBlockEntity keeper = buildNetwork(helper);
		StockKeeperTooltipProvider provider = new StockKeeperTooltipProvider();
		Player player = helper.makeMockPlayer(GameType.SURVIVAL);

		helper.startSequence()
				.thenIdle(BOOT_TICKS)
				.thenExecute(() -> {
					// Enough iron above target (0) + margin (16) to start a normal 20-tick compression craft.
					grid(helper, keeper).getStorageService().getInventory().insert(
							AEItemKey.of(Items.IRON_INGOT), 64, Actionable.MODULATE, IActionSource.ofMachine(keeper));
					keeper.setRuleItem(0, AEItemKey.of(Items.IRON_INGOT));
					keeper.setRuleTarget(0, 0);
					keeper.runRules();
				})
				.thenWaitUntil(() -> check(helper, keeper.isBusy(), "Stock Keeper never started crafting"))
				.thenExecute(() -> {
					List<String> lines = render(provider, player, keeper);
					check(helper, lines.stream().noneMatch(
							s -> s.contains("stuck_outbox") || s.contains("storage full")),
							"Stock Keeper falsely showed stuck_outbox during normal craft: " + lines);
				})
				.thenSucceed();
	}

	/**
	 * DOCUMENTATION.md: Jade readouts show why a Rule bus is stuck. A Rule Import Bus facing items
	 * that the ME network refuses (no storage room) must report the network-refusal stuck line, and
	 * clear it once storage room is provided.
	 */
	static void ruleImportBusTooltipNetworkRefused(GameTestHelper helper) {
		BlockPos energy = new BlockPos(0, 1, 1);
		BlockPos drivePos = new BlockPos(1, 1, 1);
		BlockPos cableRel = new BlockPos(2, 1, 1);
		BlockPos chestRel = new BlockPos(2, 1, 0);

		helper.setBlock(energy, AEBlocks.CREATIVE_ENERGY_CELL.block());
		helper.setBlock(drivePos, AEBlocks.DRIVE.block());
		BlockPos cableAbs = helper.absolutePos(cableRel);
		PartHelper.setPart(helper.getLevel(), cableAbs, null, null, AEParts.GLASS_CABLE.item(AEColor.TRANSPARENT));
		RuleImportBusPart bus = PartHelper.setPart(helper.getLevel(), cableAbs, Direction.NORTH, null,
				BusContent.importBus.get());
		helper.setBlock(chestRel, Blocks.CHEST);
		ChestBlockEntity.class.cast(helper.getBlockEntity(chestRel)).setItem(0, new ItemStack(Items.IRON_INGOT, 16));
		bus.getUpgrades().addItems(BusNetwork.filterCard(false, Rule.of(RuleKind.TAG, "#c:ingots", true)));

		RuleBusTooltipProvider.IoBus provider = new RuleBusTooltipProvider.IoBus();
		Player player = helper.makeMockPlayer(GameType.SURVIVAL);

		helper.startSequence()
				.thenIdle(BusNetwork.BOOT_TICKS + 10)
				.thenExecute(() -> {
					List<String> refused = render(provider, player, bus);
					check(helper, refused.stream().anyMatch(
							s -> s.contains("stuck_refused") || s.contains("refused")),
							"Rule Import Bus tooltip omitted network refusal: " + refused);

					// Give the network storage so the bus can import and clear the refusal.
					DriveBlockEntity.class.cast(helper.getBlockEntity(drivePos)).getInternalInventory()
							.setItemDirect(0, AEItems.ITEM_CELL_64K.stack());
				})
				.thenWaitUntil(() -> check(helper,
						ChestBlockEntity.class.cast(helper.getBlockEntity(chestRel)).getItem(0).isEmpty(),
						"bus did not import iron once storage was added"))
				.thenExecute(() -> {
					List<String> cleared = render(provider, player, bus);
					check(helper, cleared.stream().noneMatch(
							s -> s.contains("stuck_refused") || s.contains("refused")),
							"Rule Import Bus tooltip kept network refusal after clearing: " + cleared);
				})
				.thenSucceed();
	}

	/**
	 * DOCUMENTATION.md: "Sneak and right-click with a wrench takes any of the network blocks down
	 * into the inventory." Dismantling a Stock Keeper must place its Speed Cards into the player's
	 * inventory as well, with zero item entities left on the ground.
	 */
	static void wrenchStockKeeperCollectsSpeedCards(GameTestHelper helper) {
		BlockPos pos = new BlockPos(2, 1, 2);
		helper.setBlock(pos, StockContent.block.get());
		StockKeeperBlockEntity keeper = StockKeeperBlockEntity.class.cast(helper.getBlockEntity(pos));
		keeper.getUpgrades().addItems(AEItems.SPEED_CARD.stack(2));

		ServerPlayer player = SecurityNetwork.player(helper, "wrench_cards");
		WrenchTests.click(helper, player, pos, true);

		check(helper, helper.getBlockState(pos).isAir(), "Stock Keeper was not dismantled");
		check(helper, player.getInventory().countItem(StockContent.block.get().asItem()) == 1,
				"Stock Keeper did not enter inventory");
		check(helper, player.getInventory().countItem(AEItems.SPEED_CARD.asItem()) == 2,
				"Speed Cards did not enter inventory: got "
						+ player.getInventory().countItem(AEItems.SPEED_CARD.asItem()));
		List<ItemEntity> ground = helper.getLevel().getEntitiesOfClass(ItemEntity.class,
				new AABB(helper.absolutePos(pos)).inflate(3));
		check(helper, ground.isEmpty(), "Speed Cards dropped on the ground instead of inventory: " + ground);
		helper.succeed();
	}

	private static <T> List<String> render(ServerDataProvider<T> server, Player player, T target) {
		@SuppressWarnings("unchecked")
		var body = (BodyProvider<T>) server;
		CompoundTag data = new CompoundTag();
		server.provideServerData(player, target, data);
		List<String> lines = new ArrayList<>();
		TooltipBuilder builder = new TooltipBuilder() {
			@Override
			public void addLine(Component line) {
				lines.add(line.getString());
			}

			@Override
			public void addLine(Component line, ResourceLocation id) {
				lines.add(line.getString());
			}
		};
		body.buildTooltip(target, new TooltipContext(data, Vec3.ZERO, player), builder);
		return lines;
	}
}
