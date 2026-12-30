package com.fiw.synapse.encrypted;

import net.minecraft.world.InteractionResultHolder;
import java.util.List;
import java.util.function.Consumer;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import com.fiw.synapse.ItemStackTemplate;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import appeng.api.storage.StorageCells;

/**
 * An AE2 storage cell sealed so that only one player's guarded networks can read it. Made by
 * crafting any storage cell with an Engineering Processor; the cell keeps its contents.
 * Sneak-use in the air gives the plain cell back, to its owner only.
 */
public final class EncryptedCellItem extends Item {
	private static final String KEY = "item.applied_synapse.encrypted_cell.";

	public EncryptedCellItem(Properties properties) {
		super(properties.stacksTo(1));
	}

	/** Whatever AE2 can open as a cell, those of add-ons with a cell type of their own too, but never a sealed one. */
	public static boolean maySeal(ItemStack stack) {
		return !(stack.getItem() instanceof EncryptedCellItem) && StorageCells.isCellHandled(stack);
	}

	public static ItemStack seal(ItemStack cell) {
		ItemStack sealed = new ItemStack(EncryptedContent.item.get());
		sealed.set(EncryptedContent.sealedCell.get(), ItemStackTemplate.fromNonEmptyStack(cell.copyWithCount(1)));
		return sealed;
	}

	/** Who may take the plain cell back out: its owner, or anyone while nobody owns it. */
	public static boolean mayUnseal(ItemStack stack, Player player) {
		CellOwner owner = stack.get(EncryptedContent.owner.get());
		return owner == null || owner.id().equals(player.getUUID());
	}

	@Override
	public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
		ItemStack stack = player.getItemInHand(hand);
		ItemStackTemplate inner = stack.get(EncryptedContent.sealedCell.get());
		if (!player.isSecondaryUseActive() || inner == null) {
			return InteractionResultHolder.pass(player.getItemInHand(hand));
		}
		if (!mayUnseal(stack, player)) {
			if (!level.isClientSide()) {
				player.displayClientMessage(Component.translatable(KEY + "not_yours"), true);
			}
			return InteractionResultHolder.fail(player.getItemInHand(hand));
		}
		if (!level.isClientSide()) {
			player.setItemInHand(hand, inner.create());
		}
		return InteractionResultHolder.success(player.getItemInHand(hand));
	}

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
		ItemStackTemplate inner = stack.get(EncryptedContent.sealedCell.get());
		if (inner != null) {
			lines.add(Component.translatable(KEY + "holds", inner.create().getHoverName())
					.withStyle(ChatFormatting.GRAY));
		}
		CellOwner owner = stack.get(EncryptedContent.owner.get());
		lines.add(owner == null
				? Component.translatable(KEY + "unbound").withStyle(ChatFormatting.GRAY)
				: Component.translatable(KEY + "owner", owner.name()).withStyle(ChatFormatting.GRAY));
		lines.add(Component.translatable(KEY + "unseal").withStyle(ChatFormatting.DARK_GRAY));
	}
}
