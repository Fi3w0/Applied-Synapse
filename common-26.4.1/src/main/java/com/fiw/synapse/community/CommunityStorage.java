package com.fiw.synapse.community;

import com.fiw.synapse.core.Saturated;

import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.entity.player.Player;

import appeng.api.config.Actionable;
import appeng.api.networking.IGrid;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEKey;
import appeng.api.stacks.KeyCounter;
import appeng.api.storage.MEStorage;

/**
 * What a Community Terminal sees of its network: only the public items, taken within the
 * player's daily limits. Anything may be put in. All checks run on the server, inside the
 * storage, so no screen or packet can get around them.
 */
final class CommunityStorage implements MEStorage {
	private final CommunityTerminalPart terminal;
	private final MEStorage network;

	CommunityStorage(CommunityTerminalPart terminal, MEStorage network) {
		this.terminal = terminal;
		this.network = network;
	}

	@Override
	public long insert(AEKey what, long amount, Actionable mode, IActionSource source) {
		return network.insert(what, amount, mode, source);
	}

	@Override
	public long extract(AEKey what, long amount, Actionable mode, IActionSource source) {
		Player player = source.player().orElse(null);
		if (player == null || !terminal.isPublic(what)) {
			return 0;
		}
		boolean limited = terminal.isLimited(player);
		long allowed = limited ? terminal.allowance(player, what, amount) : amount;
		if (allowed <= 0) {
			return 0;
		}
		long extracted = network.extract(what, allowed, mode, source);
		if (limited && mode == Actionable.MODULATE) {
			terminal.countTake(player, what, extracted);
		}
		return extracted;
	}

	@Override
	public void getAvailableStacks(KeyCounter out) {
		IGrid grid = terminal.getMainNode().getGrid();
		if (grid == null) {
			return;
		}
		KeyCounter stored = grid.getStorageService().getCachedInventory();
		for (AEKey key : terminal.publicKeys()) {
			long amount = Saturated.wrapped(stored.get(key));
			if (amount > 0) {
				out.add(key, amount);
			}
		}
	}

	@Override
	public Component getDescription() {
		return new ItemStack(terminal.getPartItem()).getHoverName();
	}
}
