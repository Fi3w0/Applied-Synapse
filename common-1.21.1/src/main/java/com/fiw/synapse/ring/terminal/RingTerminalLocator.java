package com.fiw.synapse.ring.terminal;

import com.fiw.synapse.admin.FeatureToggleManager;
import com.fiw.synapse.core.admin.FeatureId;

import org.jetbrains.annotations.Nullable;

import appeng.menu.locator.ItemMenuHostLocator;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.BlockHitResult;

/** Tells AE2's terminal screens that their terminal is the one in the worn ring. */
public record RingTerminalLocator() implements ItemMenuHostLocator {
	public static final RingTerminalLocator INSTANCE = new RingTerminalLocator();

	@Override
	public ItemStack locateItem(Player player) {
		return player.level().isClientSide() || FeatureToggleManager.isEnabled(FeatureId.ME_RING)
				? RingTerminal.live(player) : ItemStack.EMPTY;
	}

	@Override
	@Nullable
	public BlockHitResult hitResult() {
		return null;
	}

	@Override
	public String toString() {
		return "ring";
	}
}
