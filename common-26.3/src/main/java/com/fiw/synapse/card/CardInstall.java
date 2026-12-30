package com.fiw.synapse.card;

import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.entity.BlockEntity;

import appeng.api.parts.IPartHost;
import appeng.api.upgrades.IUpgradeableObject;

/**
 * For cards that also open a screen on use. AE2 sneak-inserts a card on the server and answers
 * PASS on the client, and after a PASS the client uses the item itself, which would open the
 * card's screen on top of the insert. So the client claims the click when the target takes cards.
 */
public final class CardInstall {
	private CardInstall() {
	}

	public static InteractionResult claim(InteractionResult fromAe2, UseOnContext context) {
		var player = context.getPlayer();
		if (fromAe2 != InteractionResult.PASS || player == null || !player.isShiftKeyDown()
				|| !context.getLevel().isClientSide()) {
			return fromAe2;
		}
		BlockEntity target = context.getLevel().getBlockEntity(context.getClickedPos());
		Object holder = target instanceof IPartHost host
				? host.selectPartWorld(context.getClickLocation()).part
				: target;
		return holder instanceof IUpgradeableObject upgradeable && upgradeable.getUpgrades().size() > 0
				? InteractionResult.SUCCESS
				: fromAe2;
	}
}
