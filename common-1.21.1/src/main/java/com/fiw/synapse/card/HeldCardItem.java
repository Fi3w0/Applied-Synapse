package com.fiw.synapse.card;

import net.minecraft.world.InteractionResultHolder;
import java.util.function.BiFunction;

import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;

import appeng.items.materials.UpgradeCardItem;

/** An AE2 upgrade card with settings of its own: using it in the main hand opens its {@link HeldCardMenu}. */
public abstract class HeldCardItem extends UpgradeCardItem {
	private final BiFunction<Integer, Inventory, HeldCardMenu> screen;

	protected HeldCardItem(Properties properties, BiFunction<Integer, Inventory, HeldCardMenu> screen) {
		super(properties);
		this.screen = screen;
	}

	@Override
	public final InteractionResult onItemUseFirst(ItemStack stack, UseOnContext context) {
		return CardInstall.claim(super.onItemUseFirst(stack, context), context);
	}

	@Override
	public final InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
		if (hand != InteractionHand.MAIN_HAND) {
			return InteractionResultHolder.pass(player.getItemInHand(hand));
		}
		if (!level.isClientSide()) {
			player.openMenu(new SimpleMenuProvider((id, inventory, viewer) -> screen.apply(id, inventory),
					getName(player.getMainHandItem())));
		}
		return InteractionResultHolder.success(player.getItemInHand(hand));
	}
}
