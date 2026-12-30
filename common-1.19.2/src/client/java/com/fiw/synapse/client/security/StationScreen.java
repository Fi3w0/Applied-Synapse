package com.fiw.synapse.client.security;

import org.jetbrains.annotations.Nullable;
import net.minecraft.client.gui.components.events.GuiEventListener;
import com.fiw.synapse.client.compat.Focus;
import com.fiw.synapse.client.compat.HintBox;
import com.fiw.synapse.client.compat.Tooltips;
import com.mojang.blaze3d.vertex.PoseStack;
import java.util.List;
import java.util.Locale;

import com.fiw.synapse.client.TextFit;
import com.fiw.synapse.client.look.HotSpot;
import com.fiw.synapse.client.look.Look;
import com.fiw.synapse.codec.NetBridge;
import com.fiw.synapse.core.security.TrustList;
import com.fiw.synapse.security.SecurityStationBlockEntity.Status;
import com.fiw.synapse.security.StationMenu;
import com.fiw.synapse.security.StationPayloads;
import com.fiw.synapse.security.StationView;
import com.fiw.synapse.security.StationView.Member;

import com.fiw.synapse.client.compat.GuiGraphics;
import com.fiw.synapse.client.compat.Tooltip;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.player.Inventory;

/**
 * Who may use the network (trusted and online players), the access log with its search, and
 * the lockdown bar, all on one page. {@link StationScreenArt} draws the picture.
 */
public final class StationScreen extends AbstractContainerScreen<StationMenu> {
	private static final String KEY = "gui.applied_synapse.security_station.";
	private static final int TOOLTIP_WIDTH = 220;

	private final MemberList trusted = new MemberList(24, 62, 143, 4, 10, null, Component.translatable(KEY + "nobody"));
	private final MemberList online = new MemberList(24, 127, 143, 2, 13, Component.translatable(KEY + "trust"),
			Component.translatable(KEY + "nobody_online"));
	private final LogList log = new LogList(184, 81, 151, 4);
	private HotSpot lockdown;
	private HintBox search;
	private String searched = "";
	private int ticks;

	public StationScreen(StationMenu menu, Inventory inventory, Component title) {
		super(menu, inventory, title);
		imageWidth = StationScreenArt.WIDTH;
		imageHeight = StationScreenArt.HEIGHT;
	}

	@Override
	protected void init() {
		super.init();
		lockdown = addRenderableWidget(new HotSpot(leftPos + 24, topPos + 166, 312, 16, Component.empty(),
				this::toggleLockdown, this::paintLockdown));
		search = new HintBox(font, leftPos + 186, topPos + 50, 148, 10, Component.translatable(KEY + "search"));
		search.setBordered(false);
		search.setTextColor(Look.CYAN);
		search.setMaxLength(32);
		search.setValue(searched);
		TextFit.hint(font, search, Component.translatable(KEY + "search")
				.withStyle(style -> style.withColor(Look.CYAN_DIM & 0xFFFFFF)));
		addRenderableWidget(search);
		update();
	}

	private StationView view() {
		return menu.view();
	}

	private boolean guarding() {
		return view().status() == Status.GUARDING;
	}

	private void update() {
		searched = search.getValue();
		log.update(view().log(), searched);
		lockdown.active = guarding();
		Component label = Component.translatable(KEY + (view().lockdown() ? "lockdown_off" : "lockdown_on"));
		if (!label.equals(lockdown.getMessage())) {
			lockdown.setMessage(label);
			Tooltips.set(lockdown, Tooltip.create(
					Component.translatable(KEY + (view().lockdown() ? "lockdown_tip_off" : "lockdown_tip_on"))));
		}
	}

	private void toggleLockdown() {
		NetBridge.sendToServer(new StationPayloads.SetLockdown(menu.containerId, !view().lockdown()));
	}

	/** The striped bar: what a click does on the left, the state on the right. */
	private void paintLockdown(GuiGraphics g, HotSpot spot, boolean lit) {
		if (lit) {
			spot.wash(g);
		}
		boolean locked = guarding() && view().lockdown();
		Component state = Component.translatable(KEY + (locked ? "lockdown_active" : "lockdown_idle"));
		TextFit.pair(g, font, spot.getMessage(), state, leftPos + 30, topPos + 170, 272,
				spot.active ? Look.AMBER : Look.AMBER_DIM, locked ? Look.RED : Look.AMBER_DIM);
	}

	@Override
	protected void containerTick() {
		super.containerTick();
		ticks++;
		update();
	}

	private void send(boolean trust, Member member) {
		NetBridge.sendToServer(new StationPayloads.Change(menu.containerId, trust, member.id()));
		minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
	}

	@Override
	public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
		if (getFocused() == search && keyCode != 256 && keyCode != 258) {
			// Typing must not trigger the inventory key and close the screen.
			search.keyPressed(keyCode, scanCode, modifiers);
			update();
			return true;
		}
		return super.keyPressed(keyCode, scanCode, modifiers);
	}

	private boolean mayTrustMore() {
		return view().trusted().size() < TrustList.MAX_TRUSTED;
	}

	@Override
	public boolean mouseClicked(double mouseX, double mouseY, int button) {
		double x = mouseX - leftPos;
		double y = mouseY - topPos;
		if (getFocused() == search && !search.isMouseOver(mouseX, mouseY)) {
			search.setFocus(false);
			setFocused(null);
		}
		Member removed = trusted.clicked(x, y, view().trusted());
		if (removed != null) {
			send(false, removed);
			return true;
		}
		Member added = online.clicked(x, y, view().online());
		if (added != null && mayTrustMore()) {
			send(true, added);
			return true;
		}
		return super.mouseClicked(mouseX, mouseY, button);
	}

	@Override
	public boolean mouseScrolled(double mouseX, double mouseY, double scrollY) {
		double x = mouseX - leftPos;
		double y = mouseY - topPos;
		if (log.list.contains(x, y)) {
			log.scroll(scrollY);
			return true;
		}
		if (trusted.list.contains(x, y)) {
			trusted.list.scroll(scrollY, view().trusted().size());
			return true;
		}
		if (online.list.contains(x, y)) {
			online.list.scroll(scrollY, view().online().size());
			return true;
		}
		return super.mouseScrolled(mouseX, mouseY, scrollY);
	}

	@Override
	protected void renderBg(PoseStack poses, float a, int mouseX, int mouseY) {
		GuiGraphics graphics = new GuiGraphics(poses);
		StationScreenArt.background(graphics, leftPos, topPos, ticks, guarding(), guarding() && view().lockdown(),
				log.size() > 0 && log.list.offset() == 0);
	}

	@Override
	public void render(PoseStack poses, int mouseX, int mouseY, float a) {
		GuiGraphics graphics = new GuiGraphics(poses);
		renderBackground(poses);
		super.render(poses, mouseX, mouseY, a);
		graphics.flush();
		StationScreenArt.foreground(graphics, leftPos, topPos, ticks);
		if (ticks < 12) {
			Look.glow(graphics, font, Component.translatable(KEY + "boot"), leftPos + 187, topPos + 69, 146, 8, Look.CYAN,
					Look.CYAN_GLOW, TextFit.Align.LEFT);
			if (ticks >= 5) {
				TextFit.box(graphics, font, Component.translatable(KEY + "boot_log"), leftPos + 187, topPos + 82, 146, 8,
						Look.CYAN_MID);
			}
		}
		renderTooltip(poses, mouseX, mouseY);
	}

	@Override
	protected void renderLabels(PoseStack poses, int mouseX, int mouseY) {
		GuiGraphics graphics = new GuiGraphics(poses);
		int mx = mouseX - leftPos;
		int my = mouseY - topPos;
		TextFit.box(graphics, font, Component.literal(title.getString().toUpperCase(Locale.ROOT)), 30, 9, 130, 8,
				Look.WHITE);
		statusLabels(graphics);
		TextFit.pair(graphics, font, Component.translatable(KEY + "trusted"),
				Component.literal(view().trusted().size() + "/" + TrustList.MAX_TRUSTED), 27, 51, 138, Look.CYAN_MID,
				Look.CYAN_DIM);
		trusted.draw(graphics, font, view().trusted(), true, mx, my);
		TextFit.pair(graphics, font, Component.translatable(KEY + "online"),
				Component.literal(Integer.toString(view().online().size())), 27, 115, 138, Look.CYAN_MID, Look.CYAN_DIM);
		online.draw(graphics, font, view().online(), mayTrustMore(), mx, my);
		TextFit.pair(graphics, font, Component.translatable(KEY + "log"),
				Component.literal(Integer.toString(log.size())), 187, 69, 146, Look.CYAN_MID, Look.CYAN_DIM);
		LogReadout.draw(graphics, font, log, mx, my);
		TextFit.box(graphics, font, Component.translatable(KEY + "hint"), 24, 193, 206, 8, Look.NAVY);
	}

	private void statusLabels(GuiGraphics graphics) {
		Status status = view().status();
		boolean locked = guarding() && view().lockdown();
		int color = locked ? Look.RED : guarding() ? Look.GREEN : status == Status.STANDBY ? Look.AMBER : Look.RED;
		Component text = Component.translatable(
				KEY + "status." + (locked ? "lockdown" : status.name().toLowerCase(Locale.ROOT)));
		if (view().owner().isEmpty()) {
			TextFit.box(graphics, font, text, 27, 28, 218, 8, color);
		} else {
			TextFit.pair(graphics, font, text, Component.translatable(KEY + "owner", view().owner()), 27, 28, 218, color,
					Look.CYAN_MID);
		}
	}

	@Override
	protected void renderTooltip(PoseStack poses, int mouseX, int mouseY) {
		GuiGraphics graphics = new GuiGraphics(poses);
		super.renderTooltip(poses, mouseX, mouseY);
		List<Component> tip = log.tooltip(mouseX - leftPos, mouseY - topPos);
		if (tip != null) {
			graphics.renderTooltip(font, tip.stream().flatMap(line -> font.split(line, TOOLTIP_WIDTH).stream())
					.toList(), mouseX, mouseY);
		}
	}

	@Override
	public void setFocused(@Nullable GuiEventListener next) {
		Focus.move(getFocused(), next);
		super.setFocused(next);
	}
}
