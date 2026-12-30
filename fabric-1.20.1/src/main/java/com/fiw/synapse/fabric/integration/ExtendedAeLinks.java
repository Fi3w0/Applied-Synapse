package com.fiw.synapse.fabric.integration;

import java.util.ArrayList;
import java.util.List;

import org.jetbrains.annotations.Nullable;

import com.fiw.synapse.security.RemoteLink;
import com.github.glodblock.extendedae.common.tileentities.TileWirelessConnector;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;

import appeng.api.networking.IGridNode;
import appeng.blockentity.grid.AENetworkBlockEntity;

/**
 * ExtendedAE's Wireless Connector. It only links anew when its frequency changes, so
 * it is taken off its frequency and put back within one tick.
 */
final class ExtendedAeLinks {
	static List<RemoteLink> of(IGridNode device) {
		List<RemoteLink> links = new ArrayList<>();
		if (device.getOwner() instanceof TileWirelessConnector connector) {
			add(links, connector.getLevel(), connector.getOtherSide(), () -> {
				long frequency = connector.getFrequency();
				connector.setFreq(0);
				connector.serverTick();
				connector.setFreq(frequency);
				connector.serverTick();
			});
		}
		return links;
	}

	private static void add(List<RemoteLink> links, Level level, @Nullable BlockPos other, Runnable reconnect) {
		if (other != null && level.isLoaded(other)
				&& level.getBlockEntity(other) instanceof AENetworkBlockEntity block
				&& block.getMainNode().getNode() != null) {
			links.add(new RemoteLink(block.getMainNode().getNode(), reconnect));
		}
	}

	private ExtendedAeLinks() {
	}
}
