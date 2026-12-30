package com.fiw.synapse.scanner;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.fiw.synapse.admin.FeatureToggleManager;
import com.fiw.synapse.core.admin.FeatureId;
import com.fiw.synapse.core.scanner.ProblemKind;
import com.fiw.synapse.scanner.Devices.Device;
import com.fiw.synapse.tooltip.TimeText;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;

import appeng.api.config.LockCraftingMode;
import appeng.api.crafting.PatternDetailsHelper;
import appeng.api.inventories.InternalInventory;

/**
 * Pattern provider checks: providers that cannot push to their machine, providers locked until
 * a result or pulse comes back, and broken patterns. A pattern is broken when AE2 can no longer
 * read it, which is what happens after a datapack or KubeJS reload removes or changes its
 * recipe. AE2 keeps a provider's old reading until its inventory changes, so the scanner reads
 * the patterns itself, once per provider until its patterns or the recipe set change.
 */
final class ProviderChecks {
	private final NetworkRecord record;
	private final Map<Device, Component> busy = new HashMap<>();
	private final Map<Device, Component> waiting = new HashMap<>();
	private final Map<Device, Component> names = new HashMap<>();
	private final Map<Device, Component> waitingDetail = new HashMap<>();

	ProviderChecks(NetworkRecord record) {
		this.record = record;
	}

	void check(Device device, Component name, ProviderState state, ServerLevel level, List<Problem> out) {
		names.put(device, name);
		if (state.busy()) {
			busy.put(device, name);
		}
		LockCraftingMode lock = state.lock();
		if (lock == LockCraftingMode.LOCK_UNTIL_RESULT || lock == LockCraftingMode.LOCK_UNTIL_PULSE) {
			waiting.put(device, name);
			var unlock = state.unlock();
			waitingDetail.put(device, unlock != null
					? Component.translatable("scanner.applied_synapse.detail.waiting_result",
							unlock.what().getDisplayName())
					: Component.translatable("scanner.applied_synapse.detail.waiting_pulse"));
		}
		checkPatterns(device, name, state.patterns(), level, out);
	}

	/** Looks only for broken patterns, for the devices of other mods that hold patterns. */
	void checkPatterns(Device device, Component name, InternalInventory patterns, ServerLevel level,
			List<Problem> out) {
		names.put(device, name);
		if (!FeatureToggleManager.isEnabled(FeatureId.BROKEN_PATTERN_CHECK)) {
			return;
		}
		NetworkRecord.PatternCheck check = brokenPatterns(device, patterns, level);
		if (check.broken() > 0) {
			out.add(new Problem(device.pos().dimension(), Devices.box(ProblemKind.BROKEN_PATTERN, device.pos()), name,
					Component.translatable("scanner.applied_synapse.detail.broken_patterns",
							check.broken(), check.total(), BrokenPatternNames.list(check.names()))));
		}
	}

	/** Adds the providers that have been blocked or waiting for at least the stuck time. */
	void finish(long elapsed, long stuckTicks, List<Problem> out) {
		record.patterns.keySet().retainAll(names.keySet());
		record.blockedProviders.update(busy.keySet(), elapsed);
		record.waitingProviders.update(waiting.keySet(), elapsed);
		busy.forEach((device, name) -> {
			long held = record.blockedProviders.held(device);
			if (held >= stuckTicks) {
				out.add(new Problem(device.pos().dimension(), Devices.box(ProblemKind.PROVIDER_BLOCKED, device.pos()), name,
						Component.translatable("scanner.applied_synapse.detail.for_seconds", TimeText.ofTicks(held))));
			}
		});
		waiting.forEach((device, name) -> {
			if (record.waitingProviders.held(device) >= stuckTicks) {
				out.add(new Problem(device.pos().dimension(), Devices.box(ProblemKind.PROVIDER_WAITING, device.pos()), name, waitingDetail.get(device)));
			}
		});
	}

	private NetworkRecord.PatternCheck brokenPatterns(Device device, InternalInventory inventory, ServerLevel level) {
		int hash = 1;
		int total = 0;
		for (ItemStack stack : inventory) {
			hash = hash * 31 + java.util.Objects.hash(stack.getItem(), stack.getTag());
			if (!stack.isEmpty()) {
				total++;
			}
		}
		Object recipes = level.getServer().getRecipeManager();
		NetworkRecord.PatternCheck known = record.patterns.get(device);
		if (known != null && known.contentHash() == hash && known.recipes() == recipes) {
			return known;
		}
		int broken = 0;
		List<Component> brokenNames = new ArrayList<>();
		for (ItemStack stack : inventory) {
			if (!stack.isEmpty() && PatternDetailsHelper.decodePattern(stack, level) == null) {
				broken++;
				brokenNames.add(BrokenPatternNames.describe(stack));
			}
		}
		NetworkRecord.PatternCheck result = new NetworkRecord.PatternCheck(hash, recipes, total, broken,
				List.copyOf(brokenNames));
		record.patterns.put(device, result);
		return result;
	}
}
