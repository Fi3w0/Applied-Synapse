package com.fiw.synapse.neoforge;

import com.fiw.synapse.admin.FeatureToggleManager;
import com.fiw.synapse.admin.ToggleCommand;

import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;

import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;

import appeng.api.parts.IPart;
import appeng.api.parts.IPartHost;

/** Wires the admin feature toggles: JSON lifecycle, {@code /synapse toggle} and live use/place gates. */
final class AdminRegistration {
	static void register() {
		var bus = NeoForge.EVENT_BUS;
		bus.addListener(RegisterCommandsEvent.class, event -> ToggleCommand.register(event.getDispatcher()));
		bus.addListener(ServerStartedEvent.class, event -> FeatureToggleManager.start(event.getServer()));
		bus.addListener(ServerStoppingEvent.class, event -> FeatureToggleManager.stop());
		bus.addListener(AdminRegistration::rightClickItem);
		bus.addListener(AdminRegistration::rightClickBlock);
		bus.addListener(AdminRegistration::blockPlaced);
	}

	private static void rightClickItem(PlayerInteractEvent.RightClickItem event) {
		if (!FeatureToggleManager.hasAnyDisabled() || event.getLevel().isClientSide()) {
			return;
		}
		ItemStack stack = event.getItemStack();
		if (!FeatureToggleManager.isStackEnabled(stack)) {
			event.setCanceled(true);
			event.setCancellationResult(InteractionResult.FAIL);
			event.getEntity().displayClientMessage(FeatureToggleManager.disabledItemMessage(stack.getItem()), true);
		}
	}

	private static void rightClickBlock(PlayerInteractEvent.RightClickBlock event) {
		if (!FeatureToggleManager.hasAnyDisabled() || event.getLevel().isClientSide()) {
			return;
		}
		Player player = event.getEntity();
		ItemStack held = event.getItemStack();
		if (!FeatureToggleManager.isStackEnabled(held)) {
			event.setCanceled(true);
			event.setCancellationResult(InteractionResult.FAIL);
			player.displayClientMessage(FeatureToggleManager.disabledItemMessage(held.getItem()), true);
			return;
		}
		Level level = event.getLevel();
		Block block = level.getBlockState(event.getPos()).getBlock();
		if (!FeatureToggleManager.isBlockEnabled(block)) {
			event.setCanceled(true);
			event.setCancellationResult(InteractionResult.FAIL);
			player.displayClientMessage(FeatureToggleManager.disabledBlockMessage(block), true);
			return;
		}
		if (level.getBlockEntity(event.getPos()) instanceof IPartHost host) {
			IPart part = host.selectPartWorld(event.getHitVec().getLocation()).part;
			if (part != null && !FeatureToggleManager.isItemEnabled(part.getPartItem().asItem())) {
				event.setCanceled(true);
				event.setCancellationResult(InteractionResult.FAIL);
				player.displayClientMessage(FeatureToggleManager.disabledItemMessage(part.getPartItem().asItem()), true);
			}
		}
	}

	private static void blockPlaced(BlockEvent.EntityPlaceEvent event) {
		if (!FeatureToggleManager.hasAnyDisabled() || event.getLevel().isClientSide()) {
			return;
		}
		Block block = event.getPlacedBlock().getBlock();
		if (!FeatureToggleManager.isBlockEnabled(block)) {
			event.setCanceled(true);
			if (event.getEntity() instanceof Player player) {
				player.displayClientMessage(FeatureToggleManager.disabledBlockMessage(block), true);
			}
		}
	}

	private AdminRegistration() {
	}
}
