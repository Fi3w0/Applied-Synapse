package com.fiw.synapse.grid;

import java.util.function.Supplier;

import org.jetbrains.annotations.Nullable;

import net.minecraft.network.chat.Component;

import appeng.api.config.Actionable;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEKey;
import appeng.api.stacks.KeyCounter;
import appeng.api.storage.MEStorage;

/** A storage that is looked up again at every use, and empty while there is none. */
public record SupplierStorage(Supplier<@Nullable MEStorage> storage) implements MEStorage {
	@Override
	public boolean isPreferredStorageFor(AEKey what, IActionSource source) {
		MEStorage now = storage.get();
		return now != null && now.isPreferredStorageFor(what, source);
	}

	@Override
	public long insert(AEKey what, long amount, Actionable mode, IActionSource source) {
		MEStorage now = storage.get();
		return now == null ? 0 : now.insert(what, amount, mode, source);
	}

	@Override
	public long extract(AEKey what, long amount, Actionable mode, IActionSource source) {
		MEStorage now = storage.get();
		return now == null ? 0 : now.extract(what, amount, mode, source);
	}

	@Override
	public void getAvailableStacks(KeyCounter out) {
		MEStorage now = storage.get();
		if (now != null) {
			now.getAvailableStacks(out);
		}
	}

	@Override
	public Component getDescription() {
		MEStorage now = storage.get();
		return now == null ? Component.empty() : now.getDescription();
	}
}
