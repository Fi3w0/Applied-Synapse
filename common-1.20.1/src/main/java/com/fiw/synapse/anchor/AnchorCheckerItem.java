package com.fiw.synapse.anchor;

import net.minecraft.world.InteractionResultHolder;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

import com.fiw.synapse.AppliedSynapse;
import com.fiw.synapse.core.anchor.AnchorEntry;
import com.fiw.synapse.core.anchor.AnchorReport;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;

/** Hand tool that reports whether a chunk is kept loaded by an ME Spatial Anchor and whose it is. */
public class AnchorCheckerItem extends Item {
	public AnchorCheckerItem(Properties properties) {
		super(properties);
	}

	@Override
	public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
		if (!(level instanceof ServerLevel serverLevel)) {
			return InteractionResultHolder.success(player.getItemInHand(hand));
		}
		ChunkPos chunk = new ChunkPos(player.blockPosition());
		check(player, serverLevel, chunk);
		return InteractionResultHolder.consume(player.getItemInHand(hand));
	}

	@Override
	public InteractionResult useOn(UseOnContext context) {
		Player player = context.getPlayer();
		if (player == null) {
			return InteractionResult.PASS;
		}
		if (!(context.getLevel() instanceof ServerLevel serverLevel)) {
			return InteractionResult.SUCCESS;
		}
		ChunkPos chunk = new ChunkPos(context.getClickedPos());
		check(player, serverLevel, chunk);
		return InteractionResult.CONSUME;
	}

	@Override
	public void appendHoverText(ItemStack stack, @org.jetbrains.annotations.Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
		tooltip.add(Component.translatable("item.applied_synapse.anchor_checker.tooltip")
				.withStyle(ChatFormatting.GRAY));
	}

	private static void check(Player player, ServerLevel level, ChunkPos chunk) {
		AnchorReport report;
		try {
			report = AnchorLookup.inspect(level, chunk);
		} catch (LinkageError | ClassCastException e) {
			// AnchorLookup reads AE2 internals; a changed AE2 build only breaks this tool.
			AppliedSynapse.LOGGER.warn("The Anchor Checker cannot read this AE2 build's networks", e);
			player.sendSystemMessage(Component.translatable("message.applied_synapse.anchor_checker.unavailable")
					.withStyle(ChatFormatting.RED));
			return;
		}
		for (Component line : formatMessages(report)) {
			player.sendSystemMessage(line);
		}
	}

	/** Formats the chat lines sent to the player for a given chunk inspection. */
	public static List<Component> formatMessages(AnchorReport report) {
		if (!report.isLoaded()) {
			return List.of(Component.translatable("message.applied_synapse.anchor_checker.not_loaded",
					report.chunkX(), report.chunkZ()).withStyle(ChatFormatting.YELLOW));
		}
		if (report.anchors().size() == 1) {
			AnchorEntry anchor = report.anchors().get(0);
			String key = anchor.active()
					? "message.applied_synapse.anchor_checker.loaded_single"
					: "message.applied_synapse.anchor_checker.loaded_single_inactive";
			ChatFormatting color = anchor.active() ? ChatFormatting.GREEN : ChatFormatting.GOLD;
			return List.of(Component.translatable(key, report.chunkX(), report.chunkZ(),
					anchor.owner(), anchor.x(), anchor.y(), anchor.z()).withStyle(color));
		}
		List<Component> lines = new ArrayList<>(report.anchors().size() + 1);
		lines.add(Component.translatable("message.applied_synapse.anchor_checker.loaded_multi",
				report.chunkX(), report.chunkZ(), report.anchors().size()).withStyle(ChatFormatting.GREEN));
		for (AnchorEntry anchor : report.anchors()) {
			String key = anchor.active()
					? "message.applied_synapse.anchor_checker.entry"
					: "message.applied_synapse.anchor_checker.entry_inactive";
			ChatFormatting color = anchor.active() ? ChatFormatting.GRAY : ChatFormatting.GOLD;
			lines.add(Component.translatable(key, anchor.owner(), anchor.x(), anchor.y(), anchor.z())
					.withStyle(color));
		}
		return List.copyOf(lines);
	}
}
