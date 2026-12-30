package com.fiw.synapse.client.ring;

import org.jetbrains.annotations.Nullable;
import net.minecraft.client.gui.components.events.GuiEventListener;
import com.fiw.synapse.client.compat.Focus;
import com.fiw.synapse.client.compat.Tooltips;
import com.mojang.blaze3d.vertex.PoseStack;
import java.util.List;
import java.util.Locale;

import com.fiw.synapse.client.TextFit;
import com.fiw.synapse.client.TypedText;
import com.fiw.synapse.client.ae.UpgradeSlots;
import com.fiw.synapse.client.look.HotSpot;
import com.fiw.synapse.client.look.Look;
import com.fiw.synapse.ring.MeRingItem;
import com.fiw.synapse.ring.RingActionPayload;
import com.fiw.synapse.ring.RingActionPayload.Action;
import com.fiw.synapse.ring.RingContent;
import com.fiw.synapse.ring.RingMenu;
import com.fiw.synapse.ring.RingStatus;
import com.fiw.synapse.ring.RingStatusPayload;

import com.fiw.synapse.client.compat.GuiGraphics;
import com.fiw.synapse.client.compat.Tooltip;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

import appeng.util.ReadableNumberConverter;

/**
 * The ring screen. A circuit board with the ring slot and the card bays, readouts for the link,
 * the battery and the waypoints, and the lockdown switch hanging below. {@link RingScreenArt}
 * draws the picture and its animation.
 */
public final class RingScreen extends AbstractContainerScreen<RingMenu> {
	private static final String KEY = "gui.applied_synapse.ring.";
	/** The link readout, from the panel's corner. */
	private static final int LINK_X = 212;
	private static final int LINK_Y = 22;
	private static final int LINK_WIDTH = 100;
	private static final int LINK_HEIGHT = 34;
	private static final int TIP_WIDTH = 200;

	private CardBays bays;
	private WaypointPanel waypoints;
	private HotSpot lockdown;
	private int ticks;

	public RingScreen(RingMenu menu, Inventory inventory, Component title) {
		super(menu, inventory, title);
		imageWidth = RingMenu.WIDTH;
		imageHeight = RingMenu.HEIGHT;
	}

	@Override
	protected void init() {
		super.init();
		bays = new CardBays(menu, leftPos, topPos, this::addRenderableWidget);
		waypoints = new WaypointPanel(font, leftPos, topPos, this::addRenderableWidget, this::addRenderableWidget);
		lockdown = addRenderableWidget(new HotSpot(leftPos + 197, topPos + 201, 124, 24, Component.empty(),
				() -> RingKeys.send(RingActionPayload.of(Action.LOCKDOWN)), this::paintLockdown));
		updateLockdown();
	}

	@Override
	public void resize(net.minecraft.client.Minecraft client, int width, int height) {
		TypedText.keep(this, () -> super.resize(client, width, height));
	}

	private void updateLockdown() {
		RingStatusPayload status = RingView.status();
		lockdown.active = status.canLockdown();
		Component label = Component.translatable(KEY + (status.lockdown() ? "lockdown_off" : "lockdown_on"));
		Component tip = Component.translatable(KEY + (!status.canLockdown() ? "lockdown_tip_none"
				: status.lockdown() ? "lockdown_tip_off" : "lockdown_tip_on"));
		if (!label.equals(lockdown.getMessage()) || ticks % 20 == 0) {
			lockdown.setMessage(label);
			Tooltips.set(lockdown, Tooltip.create(tip));
		}
	}

	private void paintLockdown(GuiGraphics g, HotSpot spot, boolean lit) {
		if (lit) {
			spot.wash(g);
		}
		boolean locked = RingView.status().lockdown();
		TextFit.box(g, font, spot.getMessage(), leftPos + 200, topPos + 203, 88, 8,
				spot.active ? Look.AMBER : Look.AMBER_DIM);
		TextFit.box(g, font, Component.translatable(KEY + (locked ? "lockdown_active" : "lockdown_owner")),
				leftPos + 200, topPos + 213, 88, 8, locked ? Look.RED : Look.AMBER_DIM);
	}

	@Override
	protected void containerTick() {
		super.containerTick();
		ticks++;
		bays.update();
		waypoints.update();
		updateLockdown();
	}

	@Override
	public boolean mouseScrolled(double x, double y, double scrollY) {
		return waypoints.scroll(x - leftPos, y - topPos, scrollY) || super.mouseScrolled(x, y, scrollY);
	}

	@Override
	public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
		if (getFocused() == waypoints.field() && keyCode != 256 && keyCode != 258) {
			// Typing must not trigger the inventory key and close the screen.
			if ((keyCode == 257 || keyCode == 335)) {
				waypoints.addTyped();
			} else {
				waypoints.field().keyPressed(keyCode, scanCode, modifiers);
			}
			return true;
		}
		// The key that opened it closes it, like the inventory's.
		if (RingKeys.OPEN.matches(keyCode, scanCode)) {
			onClose();
			return true;
		}
		return super.keyPressed(keyCode, scanCode, modifiers);
	}

	/** What to do about a ring that is not online, and what goes into an empty slot. */
	@Override
	protected void renderTooltip(PoseStack poses, int mouseX, int mouseY) {
		GuiGraphics graphics = new GuiGraphics(poses);
		super.renderTooltip(poses, mouseX, mouseY);
		RingStatusPayload status = RingView.status();
		if (status.worn() && status.status() != RingStatus.ONLINE
				&& isHovering(LINK_X, LINK_Y, LINK_WIDTH, LINK_HEIGHT, mouseX, mouseY)) {
			graphics.renderTooltip(font, font.split(status.status().tip(), TIP_WIDTH), mouseX, mouseY);
			return;
		}
		if (hoveredSlot == null || hoveredSlot.hasItem() || !menu.getCarried().isEmpty()
				|| hoveredSlot.index >= RingMenu.OWN_SLOTS) {
			return;
		}
		graphics.renderComponentTooltip(font, hoveredSlot.index == 0
				? List.of(Component.translatable(KEY + "no_waypoints_ring"))
				: hoveredSlot.index == RingMenu.TERMINAL_SLOT ? List.of(Component.translatable(KEY + "terminal_slot"))
				: UpgradeSlots.compatible(RingContent.ring.get(), card -> MeRingItem.fits(card, hoveredSlot.index - 1)), mouseX, mouseY);
	}

	@Override
	public boolean mouseClicked(double mouseX, double mouseY, int button) {
		if (!waypoints.field().isMouseOver(mouseX, mouseY)) {
			waypoints.field().setFocus(false);
			if (getFocused() == waypoints.field()) {
				setFocused(null);
			}
		}
		return super.mouseClicked(mouseX, mouseY, button);
	}

	@Override
	protected void renderBg(PoseStack poses, float a, int mouseX, int mouseY) {
		GuiGraphics graphics = new GuiGraphics(poses);
		RingScreenArt.background(graphics, leftPos, topPos, ticks, RingView.status(), bays.lit(),
				menu.getSlot(0).hasItem());
	}

	@Override
	public void render(PoseStack poses, int mouseX, int mouseY, float a) {
		GuiGraphics graphics = new GuiGraphics(poses);
		renderBackground(poses);
		super.render(poses, mouseX, mouseY, a);
		graphics.flush();
		RingScreenArt.foreground(graphics, leftPos, topPos, ticks);
		if (ticks < 12) {
			Look.glow(graphics, font, Component.translatable(KEY + "boot"), leftPos + 217, topPos + 26, 90, 8, Look.CYAN,
					Look.CYAN_GLOW, TextFit.Align.LEFT);
			if (ticks >= 4) {
				TextFit.box(graphics, font, Component.translatable(KEY + "boot_link"), leftPos + 217, topPos + 66, 90, 8,
						Look.CYAN_MID);
			}
		}
		renderTooltip(poses, mouseX, mouseY);
	}

	private static Component upper(Component text) {
		return Component.literal(text.getString().toUpperCase(Locale.ROOT));
	}

	@Override
	protected void renderLabels(PoseStack poses, int mouseX, int mouseY) {
		GuiGraphics graphics = new GuiGraphics(poses);
		TextFit.box(graphics, font, upper(title), 32, 7, 66, 8, Look.WHITE);
		TextFit.box(graphics, font, upper(playerInventoryTitle), 20, 120, 124, 8, Look.NAVY);
		bays.labels(graphics, font);
		linkLabels(graphics);
		batteryLabels(graphics);
		waypoints.labels(graphics, font, mouseX - leftPos, mouseY - topPos);
	}

	private void linkLabels(GuiGraphics graphics) {
		RingStatusPayload status = RingView.status();
		if (!status.worn() || status.status() != RingStatus.ONLINE) {
			// Two lines beside the signal bars: the reason can be long.
			Component reason = status.worn() ? status.status().text() : Component.translatable(KEY + "none");
			TextFit.box(graphics, font, upper(reason), 217, 26, 68, 28, Look.RED);
			return;
		}
		Look.glow(graphics, font, upper(status.status().text()), 217, 26, 66, 8, Look.CYAN, Look.CYAN_GLOW,
				TextFit.Align.LEFT);
		GlobalPos link = status.linkTarget();
		if (link != null) {
			TextFit.pair(graphics, font, Component.translatable(KEY + "access_point"),
					Component.literal(WaypointPanel.distance(link)), 217, 41, 90, Look.CYAN_MID, Look.CYAN_MID);
		}
	}

	private void batteryLabels(GuiGraphics graphics) {
		RingStatusPayload status = RingView.status();
		String percent = !status.worn() ? "--"
				: status.creative() ? "\u221E" : Math.round(RingScreenArt.fraction(status) * 100) + "%";
		TextFit.pair(graphics, font, Component.translatable(KEY + "energy"), Component.literal(percent), 217, 66, 90,
				Look.CYAN_MID, Look.MAGENTA);
		if (!status.worn()) {
			return;
		}
		Component line = status.creative() ? Component.translatable("item.applied_synapse.me_ring.creative")
				: Component.literal(amount(status.energy()) + " / " + amount(status.maxEnergy()) + " AE");
		TextFit.box(graphics, font, line, 217, 94, 90, 8, Look.CYAN_MID);
	}

	private static String amount(double energy) {
		return ReadableNumberConverter.format((long) Math.max(0, energy), 5);
	}

	@Override
	public void setFocused(@Nullable GuiEventListener next) {
		Focus.move(getFocused(), next);
		super.setFocused(next);
	}
}
