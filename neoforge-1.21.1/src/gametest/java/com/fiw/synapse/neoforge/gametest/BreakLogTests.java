package com.fiw.synapse.neoforge.gametest;

import static com.fiw.synapse.neoforge.gametest.StockKeeperTests.check;

import java.util.ArrayList;
import java.util.List;

import com.fiw.synapse.core.security.LogEntry;
import com.fiw.synapse.holo.HoloContent;
import com.fiw.synapse.holo.HoloTerminalBlockEntity;
import com.fiw.synapse.security.AccessRecorder;
import com.fiw.synapse.security.LogCodecs;

import io.netty.buffer.Unpooled;

import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.network.Filterable;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.WritableBookContent;

import net.neoforged.neoforge.network.connection.ConnectionType;

import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.GenericStack;
import appeng.core.definitions.AEBlocks;

/** The access log is saved with its chunk and sent whole: what an item carries inside must not come along. */
final class BreakLogTests {
	private static final int BOOKS = 20;

	static void heavyItems(GameTestHelper helper) {
		var owner = SecurityNetwork.player(helper, "Owner");
		var station = SecurityNetwork.station(helper, SecurityNetwork.STATION, owner);
		helper.setBlock(SecurityNetwork.STATION.above(), AEBlocks.CREATIVE_ENERGY_CELL.block());
		helper.startSequence().thenIdle(SecurityNetwork.BOOT_TICKS).thenExecute(() -> {
			var node = station.getActionableNode();
			ItemStack sword = new ItemStack(Items.DIAMOND_SWORD);
			sword.set(DataComponents.CUSTOM_NAME, Component.literal("Needle"));
			AEItemKey named = AEItemKey.of(sword);
			AccessRecorder.moved(node, null, owner, LogEntry.Action.TAKE, new GenericStack(named, 1));
			for (int i = 0; i < BOOKS; i++) {
				AccessRecorder.moved(node, null, owner, LogEntry.Action.INSERT, new GenericStack(book(i), 1));
			}
			var lines = station.log().lines();
			check(helper, lines.getLast().key().equals(named), "the log forgot the sword's name: " + lines.getLast());
			check(helper, lines.getFirst().key() instanceof AEItemKey key && key.is(Items.WRITABLE_BOOK)
					&& key.getDisplayName().getString().equals("Diary"), "the log shows " + lines.getFirst().key());
			var buffer = new RegistryFriendlyByteBuf(Unpooled.buffer(), helper.getLevel().registryAccess(),
					ConnectionType.NEOFORGE);
			LogCodecs.ENTRIES_STREAM.encode(buffer, lines);
			int bytes = buffer.readableBytes();
			buffer.release();
			check(helper, bytes < 100_000, BOOKS + " books make a log of " + bytes + " bytes");
		}).thenSucceed();
	}

	/** The hologram's icons go to every player near, inside the chunk's data. */
	static void hologram(GameTestHelper helper) {
		RingRig rig = RingRig.build(helper);
		BlockPos pedestal = new BlockPos(0, 1, 1);
		helper.setBlock(pedestal, HoloContent.block.get());
		helper.startSequence().thenIdle(RingRig.BOOT_TICKS).thenExecute(() -> rig.insert(book(0), 1))
				.thenIdle(45).thenExecute(() -> {
					var holo = HoloTerminalBlockEntity.class.cast(helper.getBlockEntity(pedestal));
					check(helper, holo.preview().size() == 1 && holo.preview().getFirst() instanceof AEItemKey key
							&& key.is(Items.WRITABLE_BOOK), "the hologram shows " + holo.preview().size() + " items");
					int bytes = holo.getUpdateTag(helper.getLevel().registryAccess()).sizeInBytes();
					check(helper, bytes < 10_000, "the hologram sends " + bytes + " bytes");
				}).thenSucceed();
	}

	/** A full book, each one different. */
	private static AEItemKey book(int number) {
		List<Filterable<String>> pages = new ArrayList<>();
		for (int page = 0; page < 100; page++) {
			pages.add(Filterable.passThrough((number + " " + page + " ").repeat(150)));
		}
		ItemStack book = new ItemStack(Items.WRITABLE_BOOK);
		book.set(DataComponents.WRITABLE_BOOK_CONTENT, new WritableBookContent(pages));
		book.set(DataComponents.CUSTOM_NAME, Component.literal("Diary"));
		return AEItemKey.of(book);
	}

	private BreakLogTests() {
	}
}
