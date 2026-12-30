package com.fiw.synapse.neoforge.client.integration;

import java.util.ArrayList;
import java.util.List;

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
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import dev.ftb.mods.ftbchunks.api.FTBChunksAPI;
import dev.ftb.mods.ftbchunks.api.client.event.MapIconEvent;
import dev.ftb.mods.ftbchunks.api.client.event.WaypointManagerEvent;
import dev.ftb.mods.ftbchunks.api.client.icon.MapIcon;
import dev.ftb.mods.ftbchunks.api.client.icon.MapType;
import dev.ftb.mods.ftbchunks.api.client.minimap.MinimapContext;
import dev.ftb.mods.ftbchunks.api.client.minimap.MinimapInfoComponent;
import dev.ftb.mods.ftbchunks.api.client.waypoint.WaypointManager;
import dev.ftb.mods.ftblibrary.ui.input.Key;
import dev.ftb.mods.ftblibrary.ui.input.MouseButton;
import dev.ftb.mods.ftblibrary.ui.BaseScreen;
import dev.ftb.mods.ftblibrary.util.TooltipList;

/**
 * Optional client-only FTB Chunks integration, isolated in one class and loaded only when
 * {@code ftbchunks} is present. Never writes to FTB Chunks' persistent files: ring waypoints
 * and team marks are added as transient waypoints and cleaned up whenever state changes.
 */
public final class FtbChunksAdapter {
	private static final ResourceLocation INFO_ID = AppliedSynapse.id("me_network");
	private static final MapIcon ACCENT = new CyberAccent();

	private static final List<dev.ftb.mods.ftbchunks.api.client.waypoint.Waypoint> ADDED = new ArrayList<>();
	private static List<MapPoint> shown = List.of();
	private static WaypointManager lastManager;

	private FtbChunksAdapter() {
	}

	/** Subscribes to FTB Chunks client events and to Applied Synapse's client network view. */
	public static void register() {
		MapIconEvent.MINIMAP.register(FtbChunksAdapter::onMapIcons);
		MapIconEvent.LARGE_MAP.register(FtbChunksAdapter::onMapIcons);
		WaypointManagerEvent.AVAILABLE.register(FtbChunksAdapter::syncWaypoints);
		FTBChunksAPI.clientApi().registerMinimapComponent(new NetworkInfoRow());
		NetworkMapView.addListener(FtbChunksAdapter::refresh);
	}

	private static void onMapIcons(MapIconEvent event) {
		if (event.getMapType() == MapType.MINIMAP) {
			event.add(ACCENT);
		}
		NetworkMapPayload map = NetworkMapView.current();
		if (!map.active() || !RingView.status().worn()) {
			return;
		}
		ResourceKey<Level> dimension = event.getDimension();
		if (!map.dimension().equals(dimension)) {
			return;
		}
		for (NetworkMarker marker : map.markers()) {
			event.add(new DeviceIcon(marker));
		}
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
		public void draw(MapType mapType, GuiGraphics graphics, int x, int y, int w, int h,
				boolean outsideVisibleArea, int iconAlpha) {
			int alpha = Math.clamp(iconAlpha, 0, 255) << 24;
			int border = alpha | (RingPalette.OUTLINE & 0xFFFFFF);
			int fill = alpha | marker.kind().rgb();
			int pad = Math.max(1, Math.min(w, h) / 4);
			graphics.fill(x + pad - 1, y + pad - 1, x + w - pad + 1, y + h - pad + 1, border);
			graphics.fill(x + pad, y + pad, x + w - pad, y + h - pad, fill);
		}
	}

	/**
	 * FTB Chunks 2101 has no minimap layers. Its minimap draws each icon in a unit square
	 * scaled to 1/16 of the map width. A player-centred icon at scale 16 follows the frame,
	 * including when the user moves or resizes it or puts the info rows above it.
	 */
	private static final class CyberAccent implements MapIcon {
		@Override
		public Vec3 getPos(float delta) {
			return Minecraft.getInstance().player.getPosition(delta);
		}

		@Override
		public double getIconScale(MapType type) {
			return 16;
		}

		@Override
		public boolean isVisible(MapType type, double distance, boolean outside) {
			RingStatusPayload status = RingView.status();
			return type == MapType.MINIMAP && status.worn() && status.active(RingCard.HUD);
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
		public void draw(MapType type, GuiGraphics graphics, int x, int y, int w, int h, boolean outside, int alpha) {
			var pose = graphics.pose();
			int size = Math.round(pose.last().pose().m00());
			if (size < 1) {
				return;
			}
			var map = NetworkMapView.current();
			int color = map.active() && map.intrusion() != null ? RingPalette.RED : RingPalette.TEAL_DIM;
			int tick = Math.max(4, size / 8);
			pose.pushPose();
			pose.scale(1f / size, 1f / size, 1);
			for (int edge = 0; edge < 2; edge++) {
				int start = edge == 0 ? 0 : size - tick;
				int end = start + tick;
				graphics.fill(start, 0, end, 1, color);
				graphics.fill(start, size - 1, end, size, color);
				graphics.fill(0, start, 1, end, color);
				graphics.fill(size - 1, start, size, end, color);
			}
			pose.popPose();
		}
	}

	private static final class NetworkInfoRow implements MinimapInfoComponent {
		@Override
		public ResourceLocation id() {
			return INFO_ID;
		}

		@Override
		public boolean shouldRender(MinimapContext context) {
			return MapStatusLine.current() != null;
		}

		@Override
		public int height(MinimapContext context) {
			return computeLineHeight(context.minecraft(), 1);
		}

		@Override
		public void render(MinimapContext context, GuiGraphics graphics, Font font) {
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

}
