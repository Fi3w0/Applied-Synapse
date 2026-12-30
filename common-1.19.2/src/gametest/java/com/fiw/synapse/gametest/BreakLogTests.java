package com.fiw.synapse.gametest;

import static com.fiw.synapse.gametest.StockKeeperTests.check;

import com.fiw.synapse.core.security.LogEntry;
import com.fiw.synapse.holo.HoloContent;
import com.fiw.synapse.holo.HoloTerminalBlockEntity;
import com.fiw.synapse.security.AccessRecorder;
import com.fiw.synapse.security.LogCodecs;

import io.netty.buffer.Unpooled;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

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
			TestCompat.name(sword, Component.literal("Needle"));
			AEItemKey named = AEItemKey.of(sword);
			AccessRecorder.moved(node, null, owner, LogEntry.Action.TAKE, new GenericStack(named, 1));
			for (int i = 0; i < BOOKS; i++) {
				AccessRecorder.moved(node, null, owner, LogEntry.Action.INSERT, new GenericStack(book(i), 1));
			}
			var lines = station.log().lines();
			check(helper, TestCompat.last(lines).key().equals(named), "the log forgot the sword's name: " + TestCompat.last(lines));
			check(helper, lines.get(0).key() instanceof AEItemKey key && key.getItem() == Items.WRITABLE_BOOK
					&& key.getDisplayName().getString().equals("Diary"), "the log shows " + lines.get(0).key());
			var buffer = new FriendlyByteBuf(Unpooled.buffer());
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
					var holo = HoloTerminalBlockEntity.class.cast(TestCompat.at(helper, pedestal));
					check(helper, holo.preview().size() == 1 && holo.preview().get(0) instanceof AEItemKey key
							&& key.getItem() == Items.WRITABLE_BOOK, "the hologram shows " + holo.preview().size() + " items");
					int bytes = TestCompat.bytes(holo.getUpdateTag());
					check(helper, bytes < 10_000, "the hologram sends " + bytes + " bytes");
				}).thenSucceed();
	}

	/** A full book, each one different. */
	private static AEItemKey book(int number) {
		var pages = new net.minecraft.nbt.ListTag();
		for (int page = 0; page < 100; page++) {
			pages.add(net.minecraft.nbt.StringTag.valueOf((number + " " + page + " ").repeat(150)));
		}
		ItemStack book = new ItemStack(Items.WRITABLE_BOOK);
		book.getOrCreateTag().put("pages", pages);
		TestCompat.name(book, Component.literal("Diary"));
		return AEItemKey.of(book);
	}

	private BreakLogTests() {
	}
}
