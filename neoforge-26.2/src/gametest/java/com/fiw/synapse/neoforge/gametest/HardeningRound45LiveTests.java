package com.fiw.synapse.neoforge.gametest;

import static com.fiw.synapse.neoforge.gametest.AutomationNetwork.check;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

import com.fiw.synapse.crafting.queue.CraftingQueueBlockEntity;
import com.fiw.synapse.crafting.queue.CraftingQueueContent;
import com.fiw.synapse.crafting.queue.QueuedCraft;
import com.fiw.synapse.machine.NetworkBlockEntity;
import com.fiw.synapse.stock.StockKeeperBlockEntity;
import com.fiw.synapse.tooltip.StockKeeperTooltipProvider;

import io.netty.buffer.Unpooled;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.storage.TagValueInput;
import net.neoforged.neoforge.network.connection.ConnectionType;

import appeng.api.networking.IGridNode;
import appeng.api.networking.ticking.IGridTickable;

/** Hardening round 45: a block with a broken value in its save works, shows and saves without a crash. */
final class HardeningRound45LiveTests {
	private static final BlockPos KEEPER = new BlockPos(2, 1, 1);
	private static final long SLOW_NANOS = 200_000_000;

	static void blocks(GameTestHelper helper) {
		StockKeeperBlockEntity keeper = StockKeeperTests.buildNetwork(helper);
		BlockPos above = KEEPER.above();
		helper.setBlock(above, CraftingQueueContent.block.get());
		var queue = helper.getBlockEntity(above, CraftingQueueBlockEntity.class);
		helper.startSequence().thenIdle(AutomationNetwork.BOOT_TICKS).thenExecute(() -> {
			check(helper, keeper.node().isActive() && queue.node().isActive(), "not online");
			List<String> faults = run(helper, keeper, HardeningRound45Tests.crafting(helper, keeper), block -> {
				block.runRules();
				block.getAvailablePatterns();
				TooltipTests.render(new StockKeeperTooltipProvider(), helper.makeMockPlayer(GameType.SURVIVAL), block);
			});
			faults.addAll(run(helper, queue, HardeningRound45Tests.waiting(helper, queue), block -> {
				var buffer = buffer(helper);
				for (QueuedCraft job : block.queue()) {
					QueuedCraft.STREAM_CODEC.encode(buffer, job);
					QueuedCraft back = QueuedCraft.STREAM_CODEC.decode(buffer);
					if (back.id() != job.id() || !back.stack().equals(job.stack())) {
						throw new IllegalStateException(job + " arrives as " + back);
					}
				}
			}));
			check(helper, faults.isEmpty(), faults.size() + ": " + String.join("\n", faults));
		}).thenSucceed();
	}

	private static <B extends NetworkBlockEntity> List<String> run(GameTestHelper helper, B block, CompoundTag saved,
			Consumer<B> show) {
		var registries = helper.getLevel().registryAccess();
		Player player = SecurityNetwork.player(helper, "Viewer");
		return sweep(saved, tag -> {
			block.loadWithComponents(TagValueInput.create(ProblemReporter.DISCARDING, registries, tag));
			var menu = ((MenuProvider) block).createMenu(1, player.getInventory(), player);
			menu.broadcastChanges();
			work(block, block.node().getNode());
			show.accept(block);
			menu.broadcastChanges();
			menu.removed(player);
			((BlockEntity) block).getUpdateTag(registries);
			block.saveWithFullMetadata(registries);
		});
	}

	private static void work(Object device, IGridNode node) {
		if (device instanceof IGridTickable tickable && node != null) {
			for (int i = 0; i < 5; i++) {
				tickable.tickingRequest(node, 20);
			}
		}
	}

	private static List<String> sweep(CompoundTag saved, Consumer<CompoundTag> life) {
		List<String> faults = new ArrayList<>();
		BrokenValues.copies(saved).forEach((name, tag) -> {
			if (name.matches(".*stack, (id|#t)]=too long")) {
				// AE2's note on an item nobody knows repeats that id, and Minecraft cannot send it.
				return;
			}
			long start = System.nanoTime();
			try {
				life.accept(tag);
			} catch (RuntimeException e) {
				faults.add(name + " threw " + e + " at " + e.getStackTrace()[0]);
			}
			if (System.nanoTime() - start > SLOW_NANOS) {
				faults.add(name + " took " + (System.nanoTime() - start) / 1_000_000 + " ms");
			}
		});
		return faults;
	}

	private static RegistryFriendlyByteBuf buffer(GameTestHelper helper) {
		return new RegistryFriendlyByteBuf(Unpooled.buffer(), helper.getLevel().registryAccess(), ConnectionType.NEOFORGE);
	}

	private HardeningRound45LiveTests() {
	}
}
