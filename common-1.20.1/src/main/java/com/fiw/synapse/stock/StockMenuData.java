package com.fiw.synapse.stock;

import com.fiw.synapse.core.Saturated;
import com.fiw.synapse.grid.NetworkList;

import net.minecraft.world.inventory.ContainerData;

import appeng.api.networking.IGridNode;
import appeng.api.stacks.AEKey;

/**
 * The numbers the screen needs besides the slots. A data value travels as 16 bits, so large
 * numbers take two. Per row: target, stored count, maximum, loose amount in the network, the switches and what is wrong; then the network
 * status and the running craft.
 */
final class StockMenuData implements ContainerData {
	static final int TARGET = 0;
	static final int STORED = 2;
	static final int MAX = 4;
	static final int LOOSE = 6;
	static final int FLAGS = 8;
	static final int TROUBLE = 9;
	static final int PER_ROW = 10;
	static final int STATUS = StockRules.SIZE * PER_ROW;
	/** The row being crafted plus one, or 0; then the progress in percent. */
	static final int JOB_ROW = STATUS + 1;
	static final int JOB_PERCENT = STATUS + 2;
	static final int SIZE = STATUS + 3;

	/** How old the loose amounts may be: an open screen asks every tick, and AE2 would list the network each time. */
	private static final int LIST_AGE = 10;

	private final StockKeeperBlockEntity keeper;

	StockMenuData(StockKeeperBlockEntity keeper) {
		this.keeper = keeper;
	}

	static int read(ContainerData data, int row, int field) {
		int index = row * PER_ROW + field;
		return (data.get(index) & 0xFFFF) | (data.get(index + 1) & 0xFFFF) << 16;
	}

	@Override
	public int get(int index) {
		if (index == STATUS) {
			return status().ordinal();
		}
		if (index == JOB_ROW) {
			return keeper.craftingRow() + 1;
		}
		if (index == JOB_PERCENT) {
			return keeper.craftingPercent();
		}
		int row = index / PER_ROW;
		int field = index % PER_ROW;
		if (field == FLAGS) {
			return keeper.rules().options(row).flags();
		}
		if (field == TROUBLE) {
			return keeper.trouble(row).ordinal();
		}
		int value = switch (field / 2 * 2) {
			case TARGET -> keeper.rules().target(row);
			case STORED -> stored(row);
			case MAX -> keeper.rules().options(row).max();
			default -> loose(row);
		};
		return (short) (field % 2 == 0 ? value : value >>> 16);
	}

	private int stored(int row) {
		DecompressionData form = keeper.form(row);
		return form == null ? 0 : (int) Math.min(Integer.MAX_VALUE, keeper.store().count(form.compressed()));
	}

	/** What the network has of the rule's item, in whole items or buckets. */
	private int loose(int row) {
		AEKey key = keeper.rules().key(row);
		IGridNode node = keeper.node().getNode();
		if (key == null || node == null || !node.isActive() || keeper.getLevel() == null) {
			return 0;
		}
		long amount = Saturated.wrapped(
				NetworkList.of(node.getGrid(), keeper.getLevel().getGameTime(), LIST_AGE).get(key));
		return (int) com.fiw.synapse.Numbers.clamp(amount / key.getAmountPerUnit(), 0, Integer.MAX_VALUE);
	}

	private StockStatus status() {
		IGridNode node = keeper.node().getNode();
		if (node == null || !node.isPowered()) {
			return StockStatus.OFFLINE;
		}
		if (!node.meetsChannelRequirements()) {
			return StockStatus.NO_CHANNEL;
		}
		return !node.isActive() ? StockStatus.OFFLINE
				: keeper.lacksRoom() ? StockStatus.STORAGE_FULL : StockStatus.ONLINE;
	}

	@Override
	public void set(int index, int value) {
	}

	@Override
	public int getCount() {
		return SIZE;
	}
}
