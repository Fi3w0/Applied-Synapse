package com.fiw.synapse.client;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import org.jetbrains.annotations.Nullable;

import com.fiw.synapse.client.ae.AePaint;
import com.fiw.synapse.client.ae.AmountField;
import com.fiw.synapse.client.ae.IconAction;
import com.fiw.synapse.client.ae.SynapseScreen;
import com.fiw.synapse.client.ae.UpgradeSlots;
import com.fiw.synapse.core.CountFormat;
import com.fiw.synapse.core.RuleOptions;
import com.fiw.synapse.stock.StockContent;
import com.fiw.synapse.stock.StockKeeperMenu;
import com.fiw.synapse.stock.StockRulePayload;
import com.fiw.synapse.stock.StockRulePayload.Field;
import com.fiw.synapse.stock.StockRules;
import com.fiw.synapse.stock.StockStatus;
import com.fiw.synapse.stock.StockTrouble;

import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

import appeng.api.behaviors.ContainerItemStrategies;
import appeng.api.behaviors.EmptyingAction;
import appeng.api.stacks.AEFluidKey;
import appeng.api.stacks.AEKey;
import appeng.api.stacks.AmountFormat;
import appeng.client.gui.AESlotWidget;
import appeng.client.gui.style.ScreenStyle;
import appeng.client.gui.widgets.AECheckbox;
import appeng.client.gui.widgets.ToolboxPanel;
import appeng.menu.SlotSemantics;
import appeng.menu.slot.AppEngSlot;
import appeng.util.Icons;

/**
 * Laid out like AE2's Interface: nine ghost slots for the rules, their compressed forms under
 * them, and the settings of the rule that is selected.
 */
public final class StockKeeperScreen extends SynapseScreen<StockKeeperMenu> {
	private static final String KEY = "gui.applied_synapse.stock_keeper.";
	private static final int ONLINE = 0xFF2E9E4F;

	private final AmountField target;
	private final AmountField maximum;
	private final IconAction above;
	private final AECheckbox refill;
	private final AECheckbox craft;
	@Nullable
	private Tooltip shownRefillTip;
	@Nullable
	private StockTrouble shownCraftTip;
	private int selected = -1;
	/** The selected slot's item last frame: a new item means new settings. */
	@Nullable
	private AEKey shownKey;
	private boolean handledRightClick;

	public StockKeeperScreen(StockKeeperMenu menu, Inventory inventory, Component title, ScreenStyle style) {
		super(menu, inventory, title, style);
		UpgradeSlots.add(widgets, menu, StockContent.block.get());
		if (menu.getToolbox().isPresent()) {
			widgets.add("toolbox", new ToolboxPanel(style, menu.getToolbox().getName()));
		}
		target = addAmount("target", Component.translatable(KEY + "target"),
				value -> send(selected, Field.TARGET, value));
		maximum = addAmount("maximum", Component.translatable(KEY + "maximum"),
				value -> send(selected, Field.MAX, value)).emptyWhenZero(Component.translatable(KEY + "none"));
		above = new IconAction(Icons.AUTO_EXPORT_ON,
				() -> send(selected, Field.VOID, menu.options(selected).voidExtra() ? 0 : 1), Component.empty());
		widgets.add("above", above);
		refill = widgets.addCheckbox("refill", Component.translatable(KEY + "refill"),
				() -> send(selected, Field.REFILL, menu.options(selected).refill() ? 0 : 1));
		craft = widgets.addCheckbox("craft", Component.translatable(KEY + "craft"),
				() -> send(selected, Field.CRAFT, menu.options(selected).craft() ? 0 : 1));
		for (Slot slot : menu.getSlots(SlotSemantics.CONFIG)) {
			((AppEngSlot) slot).setEmptyTooltip(
					() -> List.of(Component.translatable(KEY + "tooltip.item")));
		}
	}

	@Nullable
	private AEKey key(int row) {
		return row < 0 ? null : StockKeeperMenu.keyOf(menu.getSlot(row).getItem());
	}

	private void send(int row, Field field, int value) {
		AEKey key = key(row);
		if (key != null) {
			send(new StockRulePayload(menu.containerId, row, field, value, key));
		}
	}

	private void select(int row) {
		// Leaving a field applies it to the rule it was typed for.
		setFocused(null);
		selected = row;
		shownKey = null;
	}

	@Override
	protected void updateBeforeRender() {
		super.updateBeforeRender();
		if (key(selected) == null) {
			selected = -1;
			for (int row = StockRules.SIZE - 1; row >= 0; row--) {
				selected = key(row) != null ? row : selected;
			}
		}
		AEKey key = key(selected);
		boolean rule = key != null;
		target.setVisible(rule);
		maximum.setVisible(rule);
		above.setVisibility(rule);
		refill.setVisible(rule);
		craft.setVisible(rule);
		if (!rule) {
			shownKey = null;
			return;
		}
		RuleOptions options = menu.options(selected);
		if (!key.equals(shownKey)) {
			shownKey = key;
			target.show(menu.target(selected));
			maximum.show(options.max());
		}
		target.sync(menu.target(selected));
		maximum.sync(options.max());
		// Such a maximum counts as the amount kept: the rule never removes what it is meant to keep.
		boolean low = options.max() > 0 && options.max() < menu.target(selected);
		StockTrouble trouble = menu.trouble(selected);
		boolean stays = trouble == StockTrouble.NO_INVENTORY;
		boolean twice = trouble == StockTrouble.COUNTED_TWICE;
		maximum.doubt(low || stays || twice);
		maximum.setTooltipMessage(hint(key instanceof AEFluidKey ? "maximum_buckets" : "maximum",
				twice ? "maximum_twice" : low ? "maximum_low" : stays ? "maximum_stays" : "maximum_tip"));
		refill.setSelected(options.refill());
		craft.setSelected(options.craft());
		explainCraft(trouble);
		// The slot under the rule has its blocks, if it has any.
		boolean blocks = menu.getSlot(StockRules.SIZE + selected).hasItem();
		target.setTooltipMessage(hint(key instanceof AEFluidKey ? "target_buckets" : "target",
				blocks ? "target_tip" : "target_tip_alone"));
		if (refill.active != blocks || shownRefillTip == null) {
			refill.active = blocks;
			shownRefillTip = Tooltip.create(Component.translatable(KEY + (blocks ? "refill_tip" : "tooltip.no_form")));
			refill.setTooltip(shownRefillTip);
		}
		above.show(options.voidExtra() ? Icons.CONDENSER_OUTPUT_TRASH : Icons.AUTO_EXPORT_ON,
				Component.translatable(KEY + "above"),
				Component.translatable(KEY + (options.voidExtra() ? "delete" : "export")));
	}

	/** Red like the numbers when it cannot do what it says, with the reason under the mouse. */
	private void explainCraft(StockTrouble trouble) {
		if (trouble == shownCraftTip) {
			return;
		}
		shownCraftTip = trouble;
		String reason = switch (trouble) {
			case NO_PATTERN -> "craft_no_pattern";
			case CANNOT_CRAFT -> "craft_cannot";
			default -> null;
		};
		Component label = Component.translatable(KEY + "craft");
		craft.setMessage(reason == null ? label : label.copy().withStyle(style -> style.withColor(error())));
		craft.setTooltip(Tooltip.create(Component.translatable(KEY + (reason == null ? "craft_tip" : reason))));
	}

	private static List<Component> hint(String name, String tip) {
		return List.of(Component.translatable(KEY + name),
				Component.translatable(KEY + tip).withStyle(ChatFormatting.GRAY));
	}

	/**
	 * AE2 26.4.1-alpha rewrites right-clicks over any child widget (now including vanilla's
	 * {@code SlotGroup}) into left-clicks; handle right-clicks on rule slots directly so fluid
	 * buckets and rule clearing keep working.
	 */
	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		if (event.isRightMouse()) {
			Slot slot = getSlotUnderMouse();
			if (slot != null && slot.index < StockRules.SIZE) {
				slotClicked(slot, slot.index, 1, ContainerInput.PICKUP);
				handledRightClick = true;
				return true;
			}
		}
		return super.mouseClicked(event, doubleClick);
	}

	@Override
	public boolean mouseReleased(MouseButtonEvent event) {
		if (handledRightClick && event.isRightMouse()) {
			handledRightClick = false;
			return true;
		}
		return super.mouseReleased(event);
	}

	/** A click on a rule selects it; only a right click or an item in hand changes what it holds. */
	@Override
	protected void slotClicked(@Nullable Slot slot, int slotIndex, int button, ContainerInput input) {
		if (slot != null && slot.index < StockRules.SIZE) {
			boolean filled = slot.hasItem();
			select(slot.index);
			if (menu.getCarried().isEmpty() && filled && button == 0) {
				return;
			}
		}
		super.slotClicked(slot, slotIndex, button, input);
	}

	/** Right-clicking with a bucket or tank picks its fluid, with AE2's own hint. */
	@Override
	@Nullable
	protected EmptyingAction getEmptyingAction(@Nullable Slot slot, ItemStack carried) {
		return slot != null && slot.index < StockRules.SIZE && !carried.isEmpty()
				? ContainerItemStrategies.getEmptyingAction(carried)
				: super.getEmptyingAction(slot, carried);
	}

	/** A number still being typed: the target is kept, a half-typed maximum is dropped. */
	@Override
	public void onClose() {
		target.commit();
		super.onClose();
	}

	@Override
	public void drawFG(GuiGraphicsExtractor g, int offsetX, int offsetY, int mouseX, int mouseY) {
		boolean online = menu.status() == StockStatus.ONLINE;
		boolean full = menu.status() == StockStatus.STORAGE_FULL;
		Component status = Component.translatable(KEY + menu.status().name().toLowerCase(Locale.ROOT));
		int statusWidth = Math.min(font.width(status), 60);
		int x = imageWidth - 8 - statusWidth;
		TextFit.box(g, font, heading(), 8, 6, x - 18, 8, text());
		TextFit.box(g, font, status, x, 6, statusWidth, 8, online ? text() : error());
		g.fill(x - 7, 7, x - 2, 12, 0xFF413F54);
		g.fill(x - 6, 8, x - 3, 11, online ? ONLINE : error());
		drawRows(g);
		AEKey key = key(selected);
		if (key == null) {
			TextFit.box(g, font, Component.translatable(KEY + "select"), 8, 60, 160, 38, text());
			return;
		}
		if (online || full) {
			// Beside the amount to keep, it tells at a glance whether the rule is doing its work.
			Component loose = Component.translatable(KEY + (key instanceof AEFluidKey ? "in_stock" : "loose_now"),
					key.formatAmount((long) menu.loose(selected) * key.getAmountPerUnit(), AmountFormat.FULL));
			TextFit.pair(g, font, key.getDisplayName(), loose, 8, 59, 160, text(), muted());
		} else {
			label(g, key.getDisplayName(), 8, 59, 160);
		}
		label(g, Component.translatable(KEY + (key instanceof AEFluidKey ? "target_buckets" : "target")), 8, 71, 98);
		label(g, Component.translatable(KEY + (key instanceof AEFluidKey ? "maximum_buckets" : "maximum")), 8, 86, 82);
	}

	/** The amounts belong to the slots: drawn any earlier, the items cover them. */
	@Override
	protected void extractSlot(GuiGraphicsExtractor g, AESlotWidget slotWidget) {
		super.extractSlot(g, slotWidget);
		Slot slot = slotWidget.slot();
		int row = slot.index % StockRules.SIZE;
		if (slot.index >= 2 * StockRules.SIZE || key(row) == null) {
			return;
		}
		if (slot.index < StockRules.SIZE) {
			AePaint.amount(g, font, CountFormat.compact(menu.target(row)), slot.x, slot.y);
		} else if (slot.hasItem() && menu.stored(row) > 0) {
			AePaint.amount(g, font, CountFormat.compact(menu.stored(row)), slot.x, slot.y);
		}
	}

	private void drawRows(GuiGraphicsExtractor g) {
		for (int row = 0; row < StockRules.SIZE; row++) {
			if (key(row) == null) {
				continue;
			}
			Slot rule = menu.getSlot(row);
			if (row == selected) {
				g.outline(rule.x - 1, rule.y - 1, 18, 36, 0xFFDAFFFF);
			}
		}
		int busy = menu.craftingRow();
		if (busy >= 0) {
			// The progress of the built-in crafter, under the rule it works for.
			AePaint.bar(g, menu.getSlot(busy).x - 1, 55, 18, 3, menu.craftingPercent() / 100F, ONLINE);
		}
	}

	/** What the compressed form is, where there is no item to name itself. */
	@Override
	protected void extractTooltip(GuiGraphicsExtractor g, int mouseX, int mouseY) {
		super.extractTooltip(g, mouseX, mouseY);
		Slot hoveredSlot = getRawHoveredSlot();
		if (hoveredSlot == null || !menu.getCarried().isEmpty()) {
			return;
		}
		int row = hoveredSlot.index - StockRules.SIZE;
		if (row >= 0 && row < StockRules.SIZE && !hoveredSlot.hasItem()) {
			g.setTooltipForNextFrame(font,
					Component.translatable(KEY + (key(row) != null ? "tooltip.no_form" : "tooltip.compressed")),
					mouseX, mouseY);
		}
	}

	@Override
	protected List<Component> getTooltipFromContainerItem(ItemStack stack) {
		List<Component> lines = new ArrayList<>(super.getTooltipFromContainerItem(stack));
		Slot hoveredSlot = getRawHoveredSlot();
		if (hoveredSlot != null && hoveredSlot.index < StockRules.SIZE) {
			lines.add(Component.translatable(KEY + "tooltip.rule").withStyle(ChatFormatting.GRAY));
		}
		if (hoveredSlot != null && hoveredSlot.index == menu.craftingRow()) {
			lines.add(Component.translatable(KEY + "crafting", menu.craftingPercent())
					.withStyle(ChatFormatting.GRAY));
		}
		return lines;
	}
}
