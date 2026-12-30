package com.fiw.synapse.tooltip;

import net.minecraft.server.level.ServerPlayer;
import org.jetbrains.annotations.Nullable;

import com.fiw.synapse.bus.BusReport;
import com.fiw.synapse.bus.RuleBusHost;
import com.fiw.synapse.bus.RuleIOBusPart;
import com.fiw.synapse.bus.RuleStorageBusPart;
import com.fiw.synapse.filter.KeyRuleFilter;

import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;

import appeng.api.integrations.igtooltip.TooltipBuilder;
import appeng.api.integrations.igtooltip.TooltipContext;
import appeng.api.integrations.igtooltip.providers.BodyProvider;
import appeng.api.integrations.igtooltip.providers.ServerDataProvider;

/**
 * In-game tooltips (Jade/WTHIT via AE2 igtooltip) for the Rule Import, Export and Storage Buses:
 * last moved item/fluid, why a bus is stuck or idle, and extra config details with an ME Ring worn.
 */
public final class RuleBusTooltipProvider {
	private static final String KEY = TooltipFormat.KEY + "rule_bus.";

	private RuleBusTooltipProvider() {
	}

	/** The lines are the same for every Rule bus; each kind adds its own data for a ring wearer. */
	private abstract static class Lines<T extends RuleBusHost> implements ServerDataProvider<T>, BodyProvider<T> {
		@Override
		public final void provideServerData(ServerPlayer player, T bus, CompoundTag data) {
			data.putBoolean("rb", true);
			put(data, "rb_trouble", BusReport.trouble(bus));
			put(data, "rb_last", BusReport.lastMoved(bus));
			if (putRing(data, player, bus.installedFilter(), bus.regulatorLimit())) {
				ringData(bus, data);
			}
		}

		abstract void ringData(T bus, CompoundTag data);

		@Override
		public final void buildTooltip(T bus, TooltipContext context, TooltipBuilder tooltip) {
			CompoundTag data = context.serverData();
			if (!data.contains("rb")) {
				return;
			}
			if (data.contains("rb_trouble")) {
				tooltip.addLine(TooltipFormat.name(data, "rb_trouble"));
			}
			if (data.contains("rb_last")) {
				tooltip.addLine(TooltipFormat.name(data, "rb_last").copy().withStyle(ChatFormatting.GRAY));
			}
			if (TooltipFormat.hasRing(data)) {
				addRingLines(data, tooltip);
			}
		}
	}

	public static final class IoBus extends Lines<RuleIOBusPart> {
		@Override
		void ringData(RuleIOBusPart bus, CompoundTag data) {
			data.putBoolean("rb_bound_on", bus.boundEnabled());
			if (bus.boundEnabled()) {
				data.putInt("rb_bound", bus.getPriority());
				data.putBoolean("rb_bound_min", bus.boundIsMinimum());
			}
		}
	}

	public static final class StorageBus extends Lines<RuleStorageBusPart> {
		@Override
		void ringData(RuleStorageBusPart bus, CompoundTag data) {
			data.putInt("rb_prio", bus.getPriority());
		}
	}

	private static void put(CompoundTag data, String tag, @Nullable Component line) {
		if (line != null) {
			TooltipFormat.putName(data, tag, line);
		}
	}

	/** What only a ring wearer sees of any Rule bus; false when no ring is worn. */
	private static boolean putRing(CompoundTag data, Player player, KeyRuleFilter filter, long regulator) {
		boolean ring = TooltipFormat.putRing(data, player);
		if (ring) {
			if (filter != null) {
				data.putInt("rb_rules", filter.rules().rules().size());
			}
			data.putLong("rb_reg", regulator);
		}
		return ring;
	}

	private static void addRingLines(CompoundTag data, TooltipBuilder tooltip) {
		if (data.contains("rb_rules")) {
			tooltip.addLine(Component.translatable(KEY + "rules", data.getInt("rb_rules"))
					.withStyle(ChatFormatting.AQUA));
		}
		long reg = (data.contains("rb_reg") ? data.getLong("rb_reg") : -1L);
		if (reg >= 0) {
			tooltip.addLine(Component.translatable(KEY + "regulator", reg).withStyle(ChatFormatting.AQUA));
		}
		if (data.contains("rb_prio")) {
			tooltip.addLine(Component.translatable(KEY + "priority", data.getInt("rb_prio"))
					.withStyle(ChatFormatting.AQUA));
		} else if (data.getBoolean("rb_bound_on")) {
			String key = (data.contains("rb_bound_min") ? data.getBoolean("rb_bound_min") : true) ? "bound_min" : "bound_max";
			tooltip.addLine(Component.translatable(KEY + key, data.getInt("rb_bound"))
					.withStyle(ChatFormatting.AQUA));
		}
	}
}
