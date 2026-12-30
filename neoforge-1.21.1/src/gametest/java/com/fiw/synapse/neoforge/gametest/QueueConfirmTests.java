package com.fiw.synapse.neoforge.gametest;

import static com.fiw.synapse.neoforge.gametest.StockKeeperTests.check;

import java.util.UUID;

import com.fiw.synapse.crafting.queue.CraftingQueueBlockEntity;
import com.fiw.synapse.security.SecurityContent;
import com.fiw.synapse.security.SecurityStationBlockEntity;

import com.mojang.authlib.GameProfile;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;

import net.neoforged.neoforge.common.util.FakePlayerFactory;

import appeng.api.config.Actionable;
import appeng.api.networking.crafting.CalculationStrategy;
import appeng.api.networking.security.IActionSource;
import appeng.api.parts.IPartItem;
import appeng.api.parts.PartHelper;
import appeng.api.stacks.AEItemKey;
import appeng.api.storage.ISubMenuHost;
import appeng.api.util.AEColor;
import appeng.core.definitions.AEParts;
import appeng.menu.locator.MenuLocators;
import appeng.menu.me.crafting.CraftConfirmMenu;
import appeng.parts.AEBasePart;

/** Start on AE2's confirm screen queues the job when the only CPU is busy. */
final class QueueConfirmTests {
	private static final AEItemKey COBBLE = AEItemKey.of(Items.COBBLESTONE);
	private static final AEItemKey STONE = AEItemKey.of(Items.STONE);
	/** Next to the queue block of {@link CraftingQueueTests#buildNetwork}. */
	private static final BlockPos TERMINAL = new BlockPos(0, 1, 3);
	private static final BlockPos STATION = new BlockPos(0, 2, 2);

	static void startQueuesWhenNoCpuIsFree(GameTestHelper helper) {
		CraftingQueueBlockEntity queue = CraftingQueueTests.buildNetwork(helper);
		BlockPos terminal = helper.absolutePos(TERMINAL);
		PartHelper.setPart(helper.getLevel(), terminal, null, null, AEParts.GLASS_CABLE.item(AEColor.TRANSPARENT));
		@SuppressWarnings("unchecked")
		var item = (IPartItem<?>) AEParts.CRAFTING_TERMINAL.asItem();
		var host = (ISubMenuHost) PartHelper.setPart(helper.getLevel(), terminal, Direction.UP, null, item);
		// AE2 returns to the terminal after Start, which needs a server player.
		Player player = FakePlayerFactory.get(helper.getLevel(),
				new GameProfile(UUID.randomUUID(), "queue_tester"));
		CraftConfirmMenu[] menu = new CraftConfirmMenu[1];

		helper.startSequence()
				.thenIdle(60)
				.thenExecute(() -> {
					CraftingQueueTests.activeGrid(helper, queue).getStorageService().getInventory()
							.insert(COBBLE, 32, Actionable.MODULATE, IActionSource.empty());
					check(helper, queue.enqueue(STONE, 1), "job 1 refused");
				})
				.thenWaitUntil(() -> check(helper, queue.cpus().busy() == 1, "job 1 did not start"))
				.thenExecute(() -> {
					menu[0] = new CraftConfirmMenu(1, player.getInventory(), host);
					menu[0].setLocator(MenuLocators.forPart((AEBasePart) host));
					check(helper, menu[0].planJob(STONE, 2, CalculationStrategy.REPORT_MISSING_ITEMS), "no plan");
				})
				.thenWaitUntil(() -> {
					menu[0].broadcastChanges();
					check(helper, menu[0].getPlan() != null, "still planning");
				})
				.thenExecute(() -> {
					menu[0].broadcastChanges();
					check(helper, menu[0].hasNoCPU(), "a CPU is free");
					menu[0].startJob();
					check(helper, queue.queue().size() == 1 && queue.queue().getFirst().amount() == 2,
							"not queued: " + queue.queue());
					// The machine "returns" job 1's stone, so the CPU frees up by itself.
					CraftingQueueTests.activeGrid(helper, queue).getStorageService().getInventory()
							.insert(STONE, 1, Actionable.MODULATE, IActionSource.empty());
				})
				.thenWaitUntil(() -> check(helper, queue.queue().isEmpty() && queue.cpus().busy() == 1,
						"the queued job did not start by itself"))
				// Now a Security Station of somebody else: a stranger queues nothing.
				.thenExecute(() -> {
					helper.setBlock(STATION, SecurityContent.block.get());
					SecurityStationBlockEntity.class.cast(helper.getBlockEntity(STATION))
							.placedBy(helper.makeMockPlayer(GameType.SURVIVAL));
				})
				.thenIdle(40)
				.thenExecute(() -> {
					menu[0].startJob();
					check(helper, queue.queue().isEmpty(), "a stranger queued a job");
				})
				.thenSucceed();
	}

	private QueueConfirmTests() {
	}
}
