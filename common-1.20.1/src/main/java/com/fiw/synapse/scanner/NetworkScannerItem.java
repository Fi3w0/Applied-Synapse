package com.fiw.synapse.scanner;

import net.minecraft.world.InteractionResultHolder;
import java.util.List;
import java.util.function.Consumer;

import com.fiw.synapse.grid.GridLink;
import com.fiw.synapse.grid.GridLookup;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;

import appeng.api.networking.IGrid;
import appeng.items.tools.powered.powersink.AEBasePoweredItem;

/**
 * Hand tool that outlines, through walls, the devices with problems on one ME network. Click
 * any device of the network to link it; hold it to see the outlines; right click in the air
 * for a chat report. Runs on AE energy, charged in AE2's Charger like a wireless terminal.
 */
public final class NetworkScannerItem extends AEBasePoweredItem {
	private static final double CHARGE_RATE = 800;

	public NetworkScannerItem(Properties properties) {
		super(() -> ScannerContent.settings.get().capacity(), properties.stacksTo(1));
	}

	@Override
	public double getChargeRate(ItemStack stack) {
		return CHARGE_RATE;
	}

	@Override
	public InteractionResult useOn(UseOnContext context) {
		if (!(context.getPlayer() instanceof ServerPlayer player)) {
			return context.getPlayer() == null ? InteractionResult.PASS : InteractionResult.SUCCESS;
		}
		ServerLevel level = (ServerLevel) context.getLevel();
		BlockPos pos = context.getClickedPos();
		IGrid grid = GridLookup.find(level, pos);
		if (grid == null) {
			return InteractionResult.PASS;
		}
		if (!ScannerAccess.canView(player, grid, ScannerContent.settings.get())) {
			player.displayClientMessage(Component.translatable("message.applied_synapse.network_scanner.no_access")
					.withStyle(ChatFormatting.YELLOW), true);
			return InteractionResult.FAIL;
		}
		ScannerContent.link.set(context.getItemInHand(), new GridLink(level.dimension(), pos));
		player.displayClientMessage(Component.translatable("message.applied_synapse.network_scanner.linked",
				pos.getX(), pos.getY(), pos.getZ()).withStyle(ChatFormatting.AQUA), true);
		return InteractionResult.CONSUME;
	}

	@Override
	public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
		if (!(player instanceof ServerPlayer serverPlayer)) {
			return InteractionResultHolder.success(player.getItemInHand(hand));
		}
		ScannerRun.report(serverPlayer, player.getItemInHand(hand));
		return InteractionResultHolder.consume(player.getItemInHand(hand));
	}

	@Override
	public void appendHoverText(ItemStack stack, @org.jetbrains.annotations.Nullable Level level, List<Component> lines, TooltipFlag flag) {
		super.appendHoverText(stack, level, lines, flag);
		GridLink link = ScannerContent.link.get(stack);
		if (link != null) {
			BlockPos pos = link.pos();
			lines.add(Component.translatable("item.applied_synapse.network_scanner.linked",
					pos.getX(), pos.getY(), pos.getZ()).withStyle(ChatFormatting.AQUA));
			lines.add(Component.translatable("item.applied_synapse.network_scanner.use")
					.withStyle(ChatFormatting.GRAY));
		} else {
			lines.add(Component.translatable("item.applied_synapse.network_scanner.hint")
					.withStyle(ChatFormatting.GRAY));
		}
	}
}
