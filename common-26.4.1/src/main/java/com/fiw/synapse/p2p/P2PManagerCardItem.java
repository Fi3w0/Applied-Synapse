package com.fiw.synapse.p2p;

import java.util.function.Consumer;

import org.jetbrains.annotations.Nullable;

import com.fiw.synapse.grid.GridLink;
import com.fiw.synapse.grid.GridLookup;
import com.fiw.synapse.security.GuardRules;
import com.fiw.synapse.security.NetworkGuard;

import appeng.api.networking.IGrid;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;

/**
 * Handheld advanced memory card for managing P2P tunnels on an ME network: list by name and
 * frequency, set frequencies directly by hex value, and move P2P inputs without re-linking outputs.
 */
public final class P2PManagerCardItem extends Item {
	public P2PManagerCardItem(Properties properties) {
		super(properties.stacksTo(1));
	}

	@Nullable
	public static GridLink binding(ItemStack stack) {
		return stack.get(P2PContent.binding.get());
	}

	public static void setBinding(ItemStack stack, GridLink binding) {
		stack.set(P2PContent.binding.get(), binding);
	}

	@Override
	public InteractionResult useOn(UseOnContext context) {
		Player player = context.getPlayer();
		if (player == null || context.getHand() != InteractionHand.MAIN_HAND) {
			return InteractionResult.PASS;
		}
		if (!(context.getLevel() instanceof ServerLevel serverLevel)) {
			return InteractionResult.SUCCESS;
		}
		ItemStack stack = context.getItemInHand();
		BlockPos pos = context.getClickedPos();
		IGrid grid = GridLookup.find(serverLevel, pos);
		if (binding(stack) != null && !player.isSecondaryUseActive()) {
			if (grid != null && !isBound(stack, serverLevel, grid)) {
				// The list that opens is not about the block clicked: say so, and how to switch.
				player.sendSystemMessage(Component.translatable("message.applied_synapse.p2p_manager.other_network")
						.withStyle(ChatFormatting.YELLOW));
			}
			openScreen(player, stack);
			return InteractionResult.SUCCESS_SERVER;
		}
		if (grid == null) {
			player.sendOverlayMessage(Component.translatable("message.applied_synapse.p2p_manager.not_network")
					.withStyle(ChatFormatting.YELLOW));
			return InteractionResult.SUCCESS_SERVER;
		}
		NetworkGuard guard = NetworkGuard.of(grid);
		if (guard != null && !guard.mayUse(player.getUUID())) {
			player.sendOverlayMessage(GuardRules.denied(guard));
			return InteractionResult.FAIL;
		}
		setBinding(stack, new GridLink(serverLevel.dimension(), pos));
		openScreen(player, stack);
		return InteractionResult.SUCCESS_SERVER;
	}

	/** Whether the card is bound to this network. */
	private static boolean isBound(ItemStack stack, ServerLevel level, IGrid grid) {
		P2PCollector.BoundGrid bound = P2PCollector.resolveBound(level.getServer(), binding(stack));
		return bound != null && bound.grid() == grid;
	}

	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		if (hand != InteractionHand.MAIN_HAND) {
			return InteractionResult.PASS;
		}
		ItemStack stack = player.getMainHandItem();
		if (!(level instanceof ServerLevel)) {
			return InteractionResult.SUCCESS;
		}
		if (binding(stack) == null) {
			player.sendOverlayMessage(Component.translatable("message.applied_synapse.p2p_manager.unbound")
					.withStyle(ChatFormatting.YELLOW));
			return InteractionResult.SUCCESS_SERVER;
		}
		openScreen(player, stack);
		return InteractionResult.SUCCESS_SERVER;
	}

	private void openScreen(Player player, ItemStack stack) {
		player.openMenu(new SimpleMenuProvider((id, inventory, p) -> new P2PManagerMenu(id, inventory),
				getName(stack)));
	}

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display,
			Consumer<Component> lines, TooltipFlag flag) {
		GridLink bound = binding(stack);
		if (bound != null) {
			BlockPos pos = bound.pos();
			lines.accept(Component.translatable("item.applied_synapse.p2p_manager_card.bound",
					pos.getX(), pos.getY(), pos.getZ()).withStyle(ChatFormatting.AQUA));
			lines.accept(Component.translatable("item.applied_synapse.p2p_manager_card.switch")
					.withStyle(ChatFormatting.GRAY));
		} else {
			lines.accept(Component.translatable("item.applied_synapse.p2p_manager_card.hint")
					.withStyle(ChatFormatting.GRAY));
		}
	}
}
