package com.fiw.synapse.client.bus;

import net.minecraft.client.Minecraft;
import com.fiw.synapse.client.compat.Tooltips;
import com.mojang.blaze3d.vertex.PoseStack;
import com.fiw.synapse.bus.PriorityBoundHost;
import com.fiw.synapse.bus.RuleBusMenu;
import com.fiw.synapse.bus.RuleBusPayload;
import com.fiw.synapse.bus.RuleImportBusPart;
import com.fiw.synapse.bus.RuleStorageBusPart;
import com.fiw.synapse.card.CardContent;
import com.fiw.synapse.client.TextFit;
import com.fiw.synapse.client.ae.AePaint;
import com.fiw.synapse.client.ae.AmountField;
import com.fiw.synapse.client.ae.SynapseScreen;
import com.fiw.synapse.client.ae.UpgradeSlots;
import com.fiw.synapse.filter.FilterContent;

import com.fiw.synapse.client.compat.GuiGraphics;
import com.fiw.synapse.client.compat.Tooltip;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import appeng.api.config.RedstoneMode;
import appeng.api.config.Settings;
import appeng.client.gui.style.ScreenStyle;
import appeng.client.gui.widgets.AECheckbox;
import appeng.client.gui.widgets.ServerSettingToggleButton;
import appeng.client.gui.widgets.SettingToggleButton;
import appeng.client.gui.widgets.TabButton;
import appeng.core.definitions.AEItems;

/** AE2-style screen of a Rule bus: card slots on the right, and what the installed cards do. */
public class RuleBusScreen extends SynapseScreen<RuleBusMenu> {
	private static final String KEY = "gui.applied_synapse.rule_bus.";
	/** The bound's switch: alone on its line, or beside the number. */
	private static final int BOUND_ALONE = 160;
	private static final int BOUND_BESIDE = 104;
	private static final int STATE_Y = 90;

	private final SettingToggleButton<RedstoneMode> redstoneMode;
	private AECheckbox bound;
	private AmountField boundValue;
	private final TabButton editFilter;
	private final TabButton editRegulator;

	public RuleBusScreen(RuleBusMenu menu, Inventory inventory, Component title, ScreenStyle style) {
		super(menu, inventory, title, style);
		UpgradeSlots.add(widgets, menu, style);
		editFilter = editButton("editFilter", FilterContent.item.get(), "edit_filter", RuleBusPayload.Op.EDIT_FILTER);
		editRegulator = editButton("editRegulator", CardContent.regulator.get(), "edit_regulator",
				RuleBusPayload.Op.EDIT_REGULATOR);
		redstoneMode = new ServerSettingToggleButton<>(Settings.REDSTONE_CONTROLLED, RedstoneMode.IGNORE);
		addToLeftToolbar(redstoneMode);
		if (menu.getHost() instanceof RuleStorageBusPart) {
			widgets.addOpenPriorityButton();
		} else if (menu.getHost() instanceof PriorityBoundHost) {
			bound = widgets.addCheckbox("bound", Component.empty(), () -> send(
					menu.boundState == RuleBusMenu.BOUND_ON ? RuleBusPayload.Op.BOUND_OFF : RuleBusPayload.Op.BOUND_ON));
			Tooltips.set(bound, Tooltip.create(Component.translatable(KEY + "bound_tip")));
			boundValue = addAmount("boundValue", Component.translatable(KEY + "bound_value"), menu::setBound).signed();
			boundValue.show(menu.bound);
		}
	}

	/** An installed card is a button that opens the card's own screen. */
	private TabButton editButton(String id, Item card, String name, RuleBusPayload.Op op) {
		TabButton button = new TabButton(new ItemStack(card), Component.translatable(KEY + name),
				Minecraft.getInstance().getItemRenderer(), b -> {
			// A number still being typed belongs to this screen: it goes first.
			setFocused(null);
			send(op);
		});
		widgets.add(id, button);
		return button;
	}

	private void send(RuleBusPayload.Op op) {
		send(new RuleBusPayload(menu.containerId, op));
	}

	@Override
	protected void updateBeforeRender() {
		super.updateBeforeRender();
		editFilter.visible = menu.ruleCount >= 0;
		editRegulator.visible = menu.regulator >= 0;
		redstoneMode.set(menu.getRedStoneMode());
		redstoneMode.setVisibility(menu.hasUpgrade(AEItems.REDSTONE_CARD));
		if (bound != null) {
			boolean minimum = ((PriorityBoundHost) menu.getHost()).boundIsMinimum();
			bound.setMessage(switch (menu.boundState) {
				case RuleBusMenu.BOUND_ON -> Component.translatable(minimum ? KEY + "bound_min" : KEY + "bound_max");
				case RuleBusMenu.BOUND_UNAVAILABLE -> Component.translatable(KEY + "bound_unavailable");
				default -> Component.translatable(KEY + "bound_off");
			});
			bound.setWidth(menu.boundState == RuleBusMenu.BOUND_ON ? BOUND_BESIDE : BOUND_ALONE);
			bound.setSelected(menu.boundState == RuleBusMenu.BOUND_ON);
			bound.active = menu.boundState != RuleBusMenu.BOUND_UNAVAILABLE;
			boundValue.visible = menu.boundState == RuleBusMenu.BOUND_ON;
			boundValue.sync(menu.bound);
		}
	}

	/** The storage bus has AE2's priority button in the corner. */
	@Override
	protected int titleWidth() {
		return menu.getHost() instanceof RuleStorageBusPart ? 142 : super.titleWidth();
	}

	@Override
	public void onClose() {
		if (boundValue != null) {
			boundValue.commit();
		}
		super.onClose();
	}

	@Override
	public void drawFG(PoseStack poses, int offsetX, int offsetY, int mouseX, int mouseY) {
		GuiGraphics g = new GuiGraphics(poses);
		super.drawFG(poses, offsetX, offsetY, mouseX, mouseY);
		boolean filter = menu.ruleCount >= 0;
		if (filter) {
			TextFit.box(g, font, Component.translatable(KEY + "filter", menu.ruleCount), 30, 20, 138, 8,
					menu.ruleCount == 0 && !menu.elseAllow ? error() : text());
			label(g, Component.translatable(menu.elseAllow ? KEY + "else_allow" : KEY + "else_deny"), 30, 30, 138);
		} else {
			AePaint.card(g, FilterContent.item.get(), 8, 20, false);
			boolean storage = menu.getHost() instanceof RuleStorageBusPart;
			TextFit.box(g, font, Component.translatable(KEY + (storage ? "no_filter_storage" : "no_filter")), 30, 20,
					138, 18, error());
		}
		boolean regulator = menu.regulator >= 0;
		if (!regulator) {
			AePaint.card(g, CardContent.regulator.get(), 8, 44, false);
		}
		String kind = menu.getHost() instanceof RuleStorageBusPart ? "storage"
				: menu.getHost() instanceof RuleImportBusPart ? "import" : "export";
		TextFit.box(g, font, regulator ? Component.translatable(KEY + "regulator." + kind, menu.regulator)
				: Component.translatable(KEY + "no_regulator"), 30, 44, 138, 18, text());
		if (menu.trouble != null) {
			TextFit.box(g, font, menu.trouble.copy().withStyle(style -> style.withColor(error())), 8, STATE_Y, 160, 8, error());
		} else if (filter) {
			TextFit.box(g, font, menu.lastMoved != null ? menu.lastMoved : Component.translatable(KEY + "nothing_moved"),
					8, STATE_Y, 160, 8, muted());
		}
	}
}
