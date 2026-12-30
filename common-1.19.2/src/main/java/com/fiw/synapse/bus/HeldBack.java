package com.fiw.synapse.bus;

import com.fiw.synapse.SavedTags;
import net.minecraft.nbt.CompoundTag;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.ObjLongConsumer;
import java.util.function.ToLongBiFunction;

import com.fiw.synapse.codec.LenientCodecs;
import com.fiw.synapse.codec.SavedKeys;
import com.fiw.synapse.core.Saturated;

import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

import appeng.api.config.Actionable;
import appeng.api.networking.energy.IEnergySource;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEKey;
import appeng.api.stacks.GenericStack;
import appeng.api.stacks.KeyCounter;
import appeng.api.storage.MEStorage;
import appeng.api.storage.StorageHelper;

/**
 * What a Rule bus took out but could not deliver or put back, for example when a machine
 * output slot refuses items or the network fills up between the simulated and the real move.
 * The bus keeps it, saves it with the part, delivers it before any new work and drops it when
 * the part is broken. Nothing is voided.
 */
final class HeldBack {
	private final KeyCounter stacks = new KeyCounter();

	boolean isEmpty() {
		return stacks.isEmpty();
	}

	AEKey firstKey() {
		var iterator = stacks.iterator();
		return iterator.hasNext() ? iterator.next().getKey() : null;
	}

	long firstAmount() {
		var iterator = stacks.iterator();
		return iterator.hasNext() ? iterator.next().getLongValue() : 0;
	}

	void add(AEKey key, long amount) {
		if (amount > 0) {
			stacks.set(key, Saturated.add(stacks.get(key), amount));
		}
	}

	void clear() {
		stacks.clear();
	}

	/** Sends what it can into {@code target} without extra power checks; true when anything moved. */
	boolean deliver(MEStorage target, IActionSource source, BooleanSupplier attached, ObjLongConsumer<AEKey> back) {
		return deliver((key, amount) -> target.insert(key, amount, Actionable.MODULATE, source), attached, back);
	}

	/** Sends what it can into {@code target} paying AE2 storage energy; true when anything moved. */
	boolean deliverPowered(MEStorage target, IEnergySource energy, IActionSource source, BooleanSupplier attached,
			ObjLongConsumer<AEKey> back) {
		return deliver((key, amount) -> StorageHelper.poweredInsert(energy, target, key, amount, source), attached, back);
	}

	/**
	 * Each stack leaves before it is offered and only the refused part goes to {@code back}: an insert that
	 * breaks the bus drops what is still listed here, which must not include what was just delivered.
	 */
	private boolean deliver(ToLongBiFunction<AEKey, Long> insert, BooleanSupplier attached,
			ObjLongConsumer<AEKey> back) {
		boolean moved = false;
		for (AEKey key : List.copyOf(stacks.keySet())) {
			if (!attached.getAsBoolean()) {
				break;
			}
			long amount = stacks.get(key);
			stacks.remove(key, amount);
			stacks.removeZeros();
			long inserted = com.fiw.synapse.Numbers.clamp(insert.applyAsLong(key, amount), 0, amount);
			moved |= inserted > 0;
			if (inserted < amount) {
				back.accept(key, amount - inserted);
			}
		}
		return moved;
	}

	/** Adds drops without clearing, matching AE2's UpgradeablePart contract (clearContent clears). */
	void addDrops(List<ItemStack> drops, Level level, BlockPos pos) {
		for (var entry : stacks) {
			entry.getKey().addDrops(entry.getLongValue(), drops, level, pos);
		}
	}

	void write(CompoundTag output) {
		if (stacks.isEmpty()) {
			return;
		}
		List<GenericStack> list = new ArrayList<>();
		for (var entry : stacks) {
			list.add(new GenericStack(entry.getKey(), entry.getLongValue()));
		}
		SavedTags.write(output, "held_back", LenientCodecs.list(SavedKeys.STACK, Integer.MAX_VALUE), list);
	}

	void read(CompoundTag input) {
		stacks.clear();
		SavedTags.read(input, "held_back", LenientCodecs.list(SavedKeys.STACK, Integer.MAX_VALUE)).ifPresent(list -> list.forEach(stack -> {
			if (stack != null) {
				add(SavedKeys.clean(stack.what()), stack.amount());
			}
		}));
	}
}
