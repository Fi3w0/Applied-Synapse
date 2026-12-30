package com.fiw.synapse.bus;

import org.jetbrains.annotations.Nullable;

import com.fiw.synapse.tooltip.TooltipFormat;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;

import appeng.api.stacks.AEKey;

/** What a Rule bus is doing and why it stands still, in the same words on its screen and in Jade. */
public final class BusReport {
	private static final String KEY = "tooltip.applied_synapse.rule_bus.";

	private BusReport() {
	}

	/** Null while nothing keeps the bus from working. Says nothing about power or channels. */
	@Nullable
	public static Component trouble(RuleBusHost bus) {
		if (bus instanceof RuleIOBusPart io) {
			return trouble(io);
		}
		if (bus instanceof RuleStorageBusPart storage) {
			return storage.installedFilter() == null ? idle("no_filter")
					: storage.hasTarget() ? null : idle("no_target");
		}
		return null;
	}

	@Nullable
	private static Component trouble(RuleIOBusPart bus) {
		if (bus.isHoldingBack()) {
			AEKey held = bus.heldBackKey();
			return held == null ? null : stuck("holding", TooltipFormat.sendable(held.getDisplayName()),
					TooltipFormat.amount(held, bus.heldBackAmount()));
		}
		if (bus.installedFilter() == null) {
			return idle("no_filter");
		}
		if (bus.isRedstoneBlocked()) {
			return idle("redstone");
		}
		if (bus instanceof RuleExportBusPart && bus.regulatorLimit() == 0) {
			return idle("zero_limit");
		}
		if (!bus.hasTarget()) {
			return idle("no_target");
		}
		AEKey refused = bus instanceof RuleImportBusPart importBus ? importBus.refusedByNetwork() : null;
		return refused == null ? null : stuck("refused", TooltipFormat.sendable(refused.getDisplayName()));
	}

	/** What the bus moved last, or null when it moved nothing since the world was loaded. */
	@Nullable
	public static Component lastMoved(RuleBusHost bus) {
		AEKey key = bus.lastMovedKey();
		long amount = bus.lastMovedAmount();
		return key == null || amount <= 0 ? null
				: Component.translatable(KEY + "last_moved", TooltipFormat.sendable(key.getDisplayName()),
						TooltipFormat.amount(key, amount));
	}

	private static Component idle(String reason) {
		return Component.translatable(KEY + "idle_" + reason).withStyle(ChatFormatting.GOLD);
	}

	private static Component stuck(String reason, Object... about) {
		return Component.translatable(KEY + "stuck_" + reason, about).withStyle(ChatFormatting.RED);
	}
}
