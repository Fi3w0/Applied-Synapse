package com.fiw.synapse.tooltip;

import net.minecraft.server.level.ServerPlayer;
import com.fiw.synapse.core.RuleOptions;
import com.fiw.synapse.stock.DecompressionData;
import com.fiw.synapse.stock.StockKeeperBlockEntity;
import com.fiw.synapse.stock.StockRules;

import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.entity.player.Player;

import appeng.api.integrations.igtooltip.TooltipBuilder;
import appeng.api.integrations.igtooltip.TooltipContext;
import appeng.api.integrations.igtooltip.providers.BodyProvider;
import appeng.api.integrations.igtooltip.providers.ServerDataProvider;
import appeng.api.networking.IGridNode;
import appeng.api.stacks.AEFluidKey;
import appeng.api.stacks.AEKey;

/**
 * In-game tooltip (Jade/WTHIT via AE2 igtooltip) for the ME Stock Keeper: status, stuck reason
 * if its outbox is full, and configured rules (up to 3 normally, all 9 with an ME Ring worn).
 */
public final class StockKeeperTooltipProvider
		implements ServerDataProvider<StockKeeperBlockEntity>, BodyProvider<StockKeeperBlockEntity> {
	private static final String KEY = TooltipFormat.KEY + "stock_keeper.";
	private static final int NORMAL_LIMIT = 3;

	@Override
	public void provideServerData(ServerPlayer player, StockKeeperBlockEntity keeper, CompoundTag data) {
		boolean ring = TooltipFormat.putRing(data, player);
		IGridNode node = keeper.node().getNode();
		String status = node == null || !node.isPowered() ? "offline"
				: !node.meetsChannelRequirements() ? "no_channel"
						: node.isActive() ? "online" : "offline";
		data.putString("sk_status", status);
		data.putBoolean("sk_busy", keeper.isOutboxFull());

		ListTag rules = new ListTag();
		int total = 0;
		int limit = ring ? StockRules.SIZE : NORMAL_LIMIT;
		for (int row = 0; row < StockRules.SIZE; row++) {
			AEKey key = keeper.rules().key(row);
			if (key == null) {
				continue;
			}
			total++;
			if (rules.size() >= limit) {
				continue;
			}
			CompoundTag entry = new CompoundTag();
			TooltipFormat.putName(entry, "name", key.getDisplayName());
			entry.putBoolean("fluid", key instanceof AEFluidKey);
			entry.putInt("target", keeper.rules().target(row));
			DecompressionData form = keeper.form(row);
			if (form != null) {
				entry.putLong("stored", keeper.store().count(form.compressed()));
			}
			if (ring) {
				RuleOptions opts = keeper.rules().options(row);
				entry.putInt("max", opts.max());
				entry.putBoolean("void", opts.voidExtra());
				entry.putBoolean("refill", opts.refill());
				entry.putBoolean("craft", opts.craft());
			}
			rules.add(entry);
		}
		data.putInt("sk_total", total);
		data.put("sk_rules", rules);
	}

	@Override
	public void buildTooltip(StockKeeperBlockEntity keeper, TooltipContext context, TooltipBuilder tooltip) {
		CompoundTag data = context.serverData();
		if (!data.contains("sk_status")) {
			return;
		}
		boolean ring = TooltipFormat.hasRing(data);
		String status = (data.contains("sk_status") ? data.getString("sk_status") : "offline");
		if (!"online".equals(status)) {
			tooltip.addLine(Component.translatable(KEY + status).withStyle(ChatFormatting.RED));
		}
		if (data.getBoolean("sk_busy")) {
			tooltip.addLine(Component.translatable(KEY + "stuck_outbox").withStyle(ChatFormatting.RED));
		}
		int total = data.getInt("sk_total");
		if (total == 0) {
			tooltip.addLine(Component.translatable(KEY + "empty").withStyle(ChatFormatting.GRAY));
			return;
		}
		ListTag rules = data.getList("sk_rules", CompoundTag.TAG_COMPOUND);
		for (int i = 0; i < rules.size(); i++) {
			CompoundTag entry = rules.getCompound(i);
			Component name = TooltipFormat.name(entry, "name");
			boolean fluid = entry.getBoolean("fluid");
			int target = entry.getInt("target");
			String targetText = fluid ? target + " B" : Integer.toString(target);
			long stored = (entry.contains("stored") ? entry.getLong("stored") : -1L);
			Component line = stored >= 0
					? Component.translatable(KEY + "rule_compressed", name, targetText, stored)
					: Component.translatable(KEY + "rule", name, targetText);
			if (ring) {
				line = appendRingDetail(line, entry, fluid);
			}
			tooltip.addLine(line);
		}
		if (total > rules.size()) {
			tooltip.addLine(Component.translatable(KEY + "more", total - rules.size()).withStyle(ChatFormatting.GRAY));
		}
	}

	private static Component appendRingDetail(Component base, CompoundTag entry, boolean fluid) {
		MutableComponent line = base.copy();
		int max = entry.getInt("max");
		if (max > 0) {
			String key = entry.getBoolean("void") ? "detail.void" : "detail.cap";
			addDetail(line, Component.translatable(KEY + key, fluid ? max + " B" : Integer.toString(max)));
		}
		if (entry.getBoolean("refill")) {
			addDetail(line, Component.translatable(KEY + "detail.refill"));
		}
		if (entry.getBoolean("craft")) {
			addDetail(line, Component.translatable(KEY + "detail.craft"));
		}
		return line;
	}

	private static void addDetail(MutableComponent line, Component detail) {
		line.append(Component.literal(" | ").append(detail).withStyle(ChatFormatting.AQUA));
	}
}
