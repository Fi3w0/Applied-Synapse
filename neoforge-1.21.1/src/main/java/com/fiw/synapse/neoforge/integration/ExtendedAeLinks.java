package com.fiw.synapse.neoforge.integration;

import java.util.ArrayList;
import java.util.List;

import org.jetbrains.annotations.Nullable;

import com.fiw.synapse.security.RemoteLink;
import com.glodblock.github.extendedae.common.tileentities.TileWirelessConnector;
import com.glodblock.github.extendedae.common.tileentities.TileWirelessHub;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;

import appeng.api.networking.IGridNode;
import appeng.blockentity.grid.AENetworkedBlockEntity;

/**
 * ExtendedAE's Wireless Connector and Wireless Hub. A port only links anew when its frequency changes, so
 * it is taken off its frequency and put back within one tick.
 */
final class ExtendedAeLinks {
	static List<RemoteLink> of(IGridNode device) {
		List<RemoteLink> links = new ArrayList<>();
		if (device.getOwner() instanceof TileWirelessConnector connector) {
			add(links, connector.getLevel(), connector.getOtherSide(), () -> {
				long frequency = connector.getFrequency();
				connector.setFrequency(0);
				connector.serverTick();
				connector.setFrequency(frequency);
				connector.serverTick();
			});
		} else if (device.getOwner() instanceof TileWirelessHub hub) {
			for (int i = 0; i < TileWirelessHub.MAX_PORT; i++) {
				int port = i;
				add(links, hub.getLevel(), hub.getOtherSide(port), () -> {
					long frequency = hub.getFrequency(port);
					hub.setFrequency(0, port);
					hub.serverTick();
					hub.setFrequency(frequency, port);
					hub.serverTick();
				});
			}
		}
		return links;
	}

	private static void add(List<RemoteLink> links, Level level, @Nullable BlockPos other, Runnable reconnect) {
		if (other != null && level.isLoaded(other)
				&& level.getBlockEntity(other) instanceof AENetworkedBlockEntity block
				&& block.getMainNode().getNode() != null) {
			links.add(new RemoteLink(block.getMainNode().getNode(), reconnect));
		}
	}

	private ExtendedAeLinks() {
	}
}
