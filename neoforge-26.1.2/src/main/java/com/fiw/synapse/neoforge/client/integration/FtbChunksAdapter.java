package com.fiw.synapse.neoforge.client.integration;

import java.util.ArrayList;
import java.util.List;

import org.joml.Matrix3x2fStack;

import com.fiw.synapse.AppliedSynapse;
import com.fiw.synapse.client.integration.MapPoint;
import com.fiw.synapse.client.integration.MapStatusLine;
import com.fiw.synapse.client.integration.NetworkMapView;
import com.fiw.synapse.client.ring.RingPalette;
import com.fiw.synapse.client.ring.RingView;
import com.fiw.synapse.core.integration.NetworkMarker;
import com.fiw.synapse.integration.NetworkMapPayload;
import com.fiw.synapse.ring.RingCard;
import com.fiw.synapse.ring.RingStatusPayload;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import net.neoforged.neoforge.common.NeoForge;

import dev.ftb.mods.ftbchunks.api.FTBChunksAPI;
import dev.ftb.mods.ftbchunks.api.client.event.AddMinimapLayerEvent;
import dev.ftb.mods.ftbchunks.api.client.icon.MapIcon;
import dev.ftb.mods.ftbchunks.api.client.icon.MapType;
import dev.ftb.mods.ftbchunks.api.client.minimap.MinimapComponentContext;
import dev.ftb.mods.ftbchunks.api.client.minimap.MinimapInfoComponent;
import dev.ftb.mods.ftbchunks.api.client.minimap.MinimapLayerRenderer;
import dev.ftb.mods.ftbchunks.api.client.minimap.MinimapRenderContext;
import dev.ftb.mods.ftbchunks.api.client.waypoint.WaypointManager;
import dev.ftb.mods.ftbchunks.api.neoforge.FTBChunksClientEvent;
import dev.ftb.mods.ftblibrary.client.gui.input.Key;
import dev.ftb.mods.ftblibrary.client.gui.input.MouseButton;
import dev.ftb.mods.ftblibrary.client.gui.widget.BaseScreen;
import dev.ftb.mods.ftblibrary.util.TooltipList;

/**
 * Optional client-only FTB Chunks integration, isolated in one class and loaded only when
 * {@code ftbchunks} is present. Never writes to FTB Chunks' persistent files: ring waypoints
 * and team marks are added as transient waypoints and cleaned up whenever state changes.
 */
public final class FtbChunksAdapter {
	private static final Identifier INFO_ID = AppliedSynapse.id("me_network");
	private static final Identifier LAYER_ID = AppliedSynapse.id("me_accent");

	private static final List<dev.ftb.mods.ftbchunks.api.client.waypoint.Waypoint> ADDED = new ArrayList<>();
	private static List<MapPoint> shown = List.of();
	private static WaypointManager lastManager;

	private FtbChunksAdapter() {
	}

	/** Subscribes to FTB Chunks client events and to Applied Synapse's client network view. */
	public static void register() {
		var bus = NeoForge.EVENT_BUS;
		bus.addListener(FTBChunksClientEvent.MapIcon.class, FtbChunksAdapter::onMapIcons);
		bus.addListener(FTBChunksClientEvent.WaypointManagerAvailable.class, FtbChunksAdapter::onWaypointsReady);
		bus.addListener(FTBChunksClientEvent.AddMinimapLayer.class, FtbChunksAdapter::onMinimapLayers);
		NetworkMapView.addListener(FtbChunksAdapter::refresh);
	}

	private static void onMapIcons(FTBChunksClientEvent.MapIcon event) {
		NetworkMapPayload map = NetworkMapView.current();
		if (!map.active() || !RingView.status().worn()) {
			return;
		}
		ResourceKey<Level> dimension = event.getEventData().dimension();
		if (!map.dimension().equals(dimension)) {
			return;
		}
		for (NetworkMarker marker : map.markers()) {
			event.getEventData().add(new DeviceIcon(marker));
		}
	}

	private static void onWaypointsReady(FTBChunksClientEvent.WaypointManagerAvailable event) {
		syncWaypoints(event.getEventData().manager());
	}

	/** Sent once, when the client starts, right before FTB Chunks settles which info rows it shows. */
	private static void onMinimapLayers(FTBChunksClientEvent.AddMinimapLayer event) {
		FTBChunksAPI.clientApi().registerMinimapComponent(new NetworkInfoRow());
		event.getEventData().addLayer(LAYER_ID, new CyberAccentLayer(), AddMinimapLayerEvent.Order.atEnd());
	}

	private static void refresh() {
		try {
			var clientApi = FTBChunksAPI.clientApi();
			if (clientApi == null) {
				return;
			}
			clientApi.getWaypointManager().ifPresent(FtbChunksAdapter::syncWaypoints);
			clientApi.requestMinimapIconRefresh();
		} catch (RuntimeException ignored) {
			// FTB Chunks client API may not be initialized yet before a world loads.
		}
	}

	private static void syncWaypoints(WaypointManager manager) {
		List<MapPoint> points = MapPoint.current().stream()
				.filter(point -> point.dimension().equals(Minecraft.getInstance().player.level().dimension()))
				.toList();
		// The ring reports every second; each change here makes FTB Chunks save its map.
		if (manager == lastManager && points.equals(shown)) {
			return;
		}
		removeAdded();
		lastManager = manager;
		shown = points;
		for (MapPoint point : points) {
			// FTB Chunks keeps one waypoint per block, and one the player made there goes first.
			if (manager.getAllWaypoints().stream().noneMatch(there -> there.getPos().equals(point.pos()))) {
				var created = manager.addTransientWaypointAt(point.pos(), point.name());
				created.setColor(point.rgb());
				ADDED.add(created);
			}
		}
	}

	/** FTB Chunks removes by position, so only what is still ours may go. */
	private static void removeAdded() {
		for (var old : ADDED) {
			if (lastManager.getAllWaypoints().stream().anyMatch(there -> there == old)) {
				lastManager.removeWaypoint(old);
			}
		}
		ADDED.clear();
	}

	private static final class DeviceIcon implements MapIcon {
		private final NetworkMarker marker;
		private final Vec3 center;

		private DeviceIcon(NetworkMarker marker) {
			this.marker = marker;
			this.center = Vec3.atCenterOf(new BlockPos(marker.x(), marker.y(), marker.z()));
		}

		@Override
		public Vec3 getPos(float delta) {
			return center;
		}

		@Override
		public boolean isVisible(MapType mapType, double distanceToPlayer, boolean outsideVisibleArea) {
			return !mapType.isWorldIcon();
		}

		@Override
		public void addTooltip(TooltipList list) {
			list.add(Component.literal(marker.label()));
		}

		@Override
		public boolean onMousePressed(BaseScreen screen, MouseButton button) {
			return false;
		}

		@Override
		public boolean onKeyPressed(BaseScreen screen, Key key) {
			return false;
		}

		@Override
		public void draw(MapType mapType, GuiGraphicsExtractor graphics, int x, int y, int w, int h,
				boolean outsideVisibleArea, int iconAlpha) {
			int alpha = Math.clamp(iconAlpha, 0, 255) << 24;
			int border = alpha | (RingPalette.OUTLINE & 0xFFFFFF);
			int fill = alpha | marker.kind().rgb();
			int pad = Math.max(1, Math.min(w, h) / 4);
			graphics.fill(x + pad - 1, y + pad - 1, x + w - pad + 1, y + h - pad + 1, border);
			graphics.fill(x + pad, y + pad, x + w - pad, y + h - pad, fill);
		}
	}

	private static final class NetworkInfoRow implements MinimapInfoComponent {
		@Override
		public Identifier id() {
			return INFO_ID;
		}

		@Override
		public boolean shouldRender(MinimapComponentContext context) {
			return MapStatusLine.current() != null;
		}

		@Override
		public int height(MinimapComponentContext context) {
			return computeLineHeight(context.minecraft(), 1);
		}

		@Override
		public void render(MinimapComponentContext context, GuiGraphicsExtractor graphics, Font font) {
			Component line = MapStatusLine.current();
			if (line != null) {
				drawCenteredText(font, graphics, line, 0);
			}
		}

		@Override
		public Component displayName() {
			return Component.translatable("integration.applied_synapse.minimap_row");
		}
	}

	private static final class CyberAccentLayer implements MinimapLayerRenderer {
		@Override
		public boolean shouldExtract(MinimapRenderContext context) {
			RingStatusPayload status = RingView.status();
			return status.worn() && status.active(RingCard.HUD);
		}

		@Override
		public void extractLayer(GuiGraphicsExtractor graphics, Matrix3x2fStack poseStack,
				MinimapRenderContext context) {
			int size = context.size();
			// Layers are drawn around the middle of the minimap.
			int x = -size / 2;
			int y = -size / 2;
			boolean alert = NetworkMapView.current().active() && NetworkMapView.current().intrusion() != null;
			int color = alert ? RingPalette.RED : RingPalette.TEAL_DIM;
			int tick = Math.max(4, size / 8);
			// Subtle cybertech corner brackets on the minimap frame.
			graphics.fill(x, y, x + tick, y + 1, color);
			graphics.fill(x, y, x + 1, y + tick, color);
			graphics.fill(x + size - tick, y, x + size, y + 1, color);
			graphics.fill(x + size - 1, y, x + size, y + tick, color);
			graphics.fill(x, y + size - 1, x + tick, y + size, color);
			graphics.fill(x, y + size - tick, x + 1, y + size, color);
			graphics.fill(x + size - tick, y + size - 1, x + size, y + size, color);
			graphics.fill(x + size - 1, y + size - tick, x + size, y + size, color);
		}
	}
}
