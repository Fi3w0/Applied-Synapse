package com.fiw.synapse.fabric;

import com.fiw.synapse.admin.FeatureToggleManager;
import com.fiw.synapse.admin.ToggleCommand;

import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.event.player.UseItemCallback;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.BlockHitResult;

import appeng.api.parts.IPart;
import appeng.api.parts.IPartHost;

/** Wires the admin feature toggles: JSON lifecycle, {@code /synapse toggle} and live use/place gates. */
final class AdminRegistration {
	static void register() {
		CommandRegistrationCallback.EVENT.register((dispatcher, access, side) -> ToggleCommand.register(dispatcher));
		ServerLifecycleEvents.SERVER_STARTED.register(FeatureToggleManager::start);
		ServerLifecycleEvents.SERVER_STOPPING.register(server -> FeatureToggleManager.stop());
		UseItemCallback.EVENT.register(AdminRegistration::useItem);
		UseBlockCallback.EVENT.register(Guards.AFTER_GUARDS, AdminRegistration::useBlock);
		Placing.rule(AdminRegistration::mayStay);
	}

	private static InteractionResultHolder<ItemStack> useItem(Player player, Level level, InteractionHand hand) {
		ItemStack stack = player.getItemInHand(hand);
		if (FeatureToggleManager.hasAnyDisabled() && !level.isClientSide() && !FeatureToggleManager.isStackEnabled(stack)) {
			player.displayClientMessage(FeatureToggleManager.disabledItemMessage(stack.getItem()), true);
			return InteractionResultHolder.fail(stack);
		}
		return InteractionResultHolder.pass(stack);
	}

	private static InteractionResult useBlock(Player player, Level level, InteractionHand hand, BlockHitResult hit) {
		if (!FeatureToggleManager.hasAnyDisabled() || level.isClientSide()) {
			return InteractionResult.PASS;
		}
		Component refused = refused(player.getItemInHand(hand), level, hit);
		if (refused == null) {
			return InteractionResult.PASS;
		}
		player.displayClientMessage(refused, true);
		return InteractionResult.FAIL;
	}

	private static Component refused(ItemStack held, Level level, BlockHitResult hit) {
		if (!FeatureToggleManager.isStackEnabled(held)) {
			return FeatureToggleManager.disabledItemMessage(held.getItem());
		}
		Block block = level.getBlockState(hit.getBlockPos()).getBlock();
		if (!FeatureToggleManager.isBlockEnabled(block)) {
			return FeatureToggleManager.disabledBlockMessage(block);
		}
		if (level.getBlockEntity(hit.getBlockPos()) instanceof IPartHost host) {
			IPart part = host.selectPartWorld(hit.getLocation()).part;
			if (part != null && !FeatureToggleManager.isItemEnabled(part.getPartItem().asItem())) {
				return FeatureToggleManager.disabledItemMessage(part.getPartItem().asItem());
			}
		}
		return null;
	}

	private static boolean mayStay(ServerPlayer player, BlockPos pos) {
		Block block = player.level().getBlockState(pos).getBlock();
		if (!FeatureToggleManager.hasAnyDisabled() || FeatureToggleManager.isBlockEnabled(block)) {
			return true;
		}
		player.displayClientMessage(FeatureToggleManager.disabledBlockMessage(block), true);
		return false;
	}

	private AdminRegistration() {
	}
}
