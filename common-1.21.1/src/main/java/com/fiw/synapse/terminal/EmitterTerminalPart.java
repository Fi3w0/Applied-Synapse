package com.fiw.synapse.terminal;

import com.fiw.synapse.PartAppearance;
import appeng.api.parts.IPartModel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

import appeng.api.parts.IPartItem;
import appeng.menu.MenuOpener;
import appeng.menu.locator.MenuLocators;
import appeng.parts.reporting.AbstractDisplayPart;

/** Cable terminal part that lists level emitters on the network for renaming and bulk editing. */
public class EmitterTerminalPart extends AbstractDisplayPart {
	private static final PartAppearance MODELS = PartAppearance.terminal("emitter_terminal");

	@Override
	public IPartModel getStaticModels() {
		return MODELS.select(isPowered(), isActive());
	}

	public EmitterTerminalPart(IPartItem<?> partItem) {
		super(partItem, true);
	}

	@Override
	public boolean onUseWithoutItem(Player player, Vec3 pos) {
		if (!super.onUseWithoutItem(player, pos) && !isClientSide()) {
			MenuOpener.open(TerminalContent.emitterMenu.get(), player, MenuLocators.forPart(this));
		}
		return true;
	}
}
