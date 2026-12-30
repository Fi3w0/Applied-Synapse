package com.fiw.synapse.client.ae;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.IntConsumer;

import org.jetbrains.annotations.Nullable;

import com.fiw.synapse.client.Ae2Buttons;
import com.fiw.synapse.client.TextFit;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.common.ServerboundCustomPayloadPacket;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;

import guideme.GuidesCommon;
import guideme.PageAnchor;

import appeng.api.stacks.AEKey;
import appeng.client.gui.AEBaseScreen;
import appeng.client.gui.style.PaletteColor;
import appeng.client.gui.style.ScreenStyle;
import appeng.client.gui.widgets.AETextField;
import appeng.core.AppEng;
import appeng.menu.AEBaseMenu;
import appeng.menu.SlotSemantic;
import appeng.menu.SlotSemantics;

/**
 * What the mod's screens share on top of AE2's screen class: a title that fits, typed text and
 * focus that survive a resize, and the help button opening the mod's own guide.
 */
public abstract class SynapseScreen<T extends AEBaseMenu> extends AEBaseScreen<T> {
	private final List<AmountField> amounts = new ArrayList<>();
	/** The text fields with their names. */
	private final Map<AETextField, Component> texts = new LinkedHashMap<>();

	protected SynapseScreen(T menu, Inventory inventory, Component title, ScreenStyle style) {
		super(menu, inventory, title, style);
	}

	protected final int text() {
		return style.getColor(PaletteColor.DEFAULT_TEXT_COLOR).toARGB();
	}

	protected final int muted() {
		return style.getColor(PaletteColor.MUTED_TEXT_COLOR).toARGB();
	}

	protected final int error() {
		return style.getColor(PaletteColor.ERROR).toARGB();
	}

	/** Room for the title, less where a tab button sits in the corner. */
	protected int titleWidth() {
		return imageWidth - 16;
	}

	/** For screens behind a tab of another one: AE2 opens them with the title of that one, or none. */
	protected Component heading() {
		return title;
	}

	@Override
	public void drawFG(GuiGraphicsExtractor g, int offsetX, int offsetY, int mouseX, int mouseY) {
		label(g, heading(), 8, 6, titleWidth());
	}

	/** AE2 has the player's slots only inside its background images, so a plain panel gets them from one of those. */
	@Override
	public void drawBG(GuiGraphicsExtractor g, int offsetX, int offsetY, int mouseX, int mouseY,
			float partialTicks) {
		super.drawBG(g, offsetX, offsetY, mouseX, mouseY, partialTicks);
		List<Slot> own = menu.getSlots(SlotSemantics.PLAYER_INVENTORY);
		if (style.getGeneratedBackground() != null && !own.isEmpty()) {
			AePaint.inventory(g, offsetX + own.getFirst().x - 1, offsetY + own.getFirst().y - 1);
		}
	}

	/** Draws the frame around each slot of this kind, wherever the style file puts it. */
	protected final void frames(GuiGraphicsExtractor g, int offsetX, int offsetY, SlotSemantic kind) {
		for (Slot slot : menu.getSlots(kind)) {
			AePaint.slot(g, offsetX + slot.x - 1, offsetY + slot.y - 1);
		}
	}

	protected final void label(GuiGraphicsExtractor g, Component label, int x, int y, int width) {
		TextFit.box(g, font, label, x, y, width, 8, text());
	}

	protected final AmountField addAmount(String id, Component name, IntConsumer apply) {
		AmountField field = new AmountField(style, minecraftFont(), name, apply);
		amounts.add(field);
		widgets.add(id, field);
		return field;
	}

	/** One of AE2's search or name fields. */
	protected final AETextField addText(String id, Component name, Component placeholder, int maxLength) {
		return configure(widgets.addTextField(id), name, placeholder, maxLength);
	}

	protected final AETextField addNumber(String id, Component name, Component placeholder, int maxLength) {
		var field = new NumericTextField(style, minecraftFont());
		field.setBordered(false);
		field.setTextColor(0xFFFFFFFF);
		widgets.add(id, field);
		return configure(field, name, placeholder, maxLength);
	}

	private AETextField configure(AETextField field, Component name, Component placeholder, int maxLength) {
		field.setMaxLength(maxLength);
		field.setMessage(name);
		field.setPlaceholder(TextFit.cut(minecraftFont(), placeholder, field.getInnerWidth()));
		field.setTooltipMessage(List.of(name));
		texts.put(field, name);
		return field;
	}

	/** A text longer than its field is cut without a mark, so "12345" could be any number: the tooltip has it whole. */
	@Override
	protected void updateBeforeRender() {
		super.updateBeforeRender();
		texts.forEach((field, name) -> field.setTooltipMessage(font.width(field.getValue()) > field.getInnerWidth()
				? List.of(name, Component.literal(field.getValue()))
				: List.of(name)));
	}

	/** Gives a field another name, for one whose unit depends on what is chosen. */
	protected final void name(AETextField field, Component name) {
		texts.put(field, name);
	}

	/** Red, as in AE2's own number fields, for a text that would not be taken. */
	protected final void mark(AETextField field, boolean valid) {
		field.setTextColor(style.getColor(valid ? PaletteColor.TEXTFIELD_TEXT : PaletteColor.TEXTFIELD_ERROR).toARGB());
	}

	/** A label with the unit its number is in, such as "(B)" for buckets. Items have none. */
	protected static Component inUnits(Component label, @Nullable AEKey key) {
		return key == null || key.getUnitSymbol() == null ? label
				: label.copy().append(" (" + key.getUnitSymbol() + ")");
	}

	protected static int unit(@Nullable AEKey key) {
		return key == null ? 1 : key.getAmountPerUnit();
	}

	protected final Button addAction(String id, Component label, Runnable action) {
		Button button = Ae2Buttons.create(0, 0, 0, 0, label, b -> action.run());
		widgets.add(id, button);
		return button;
	}

	/** The screen's own font is not set yet while the constructor runs. */
	private static Font minecraftFont() {
		return Minecraft.getInstance().font;
	}

	protected final void send(CustomPacketPayload payload) {
		minecraft.getConnection().send(new ServerboundCustomPayloadPacket(payload));
	}

	@Override
	public void resize(int width, int height) {
		var focused = getFocused();
		amounts.forEach(field -> field.hold(true));
		super.resize(width, height);
		if (focused instanceof EditBox && children().contains(focused)) {
			setFocused(focused);
		}
		amounts.forEach(field -> field.hold(false));
	}

	@Override
	public boolean keyPressed(KeyEvent event) {
		if (event.isConfirmation() && getFocused() instanceof AmountField) {
			setFocused(null);
			return true;
		}
		return super.keyPressed(event);
	}

	/** Our pages are in the mod's own guide, named by {@code helpTopic} in the style file. */
	@Override
	protected void openHelp() {
		PageAnchor topic = getHelpTopic();
		if (topic != null) {
			GuidesCommon.openGuide(getPlayer(), AppEng.makeId("guide"), topic);
		}
	}

	@Override
	@Nullable
	protected PageAnchor getHelpTopic() {
		return style.getHelpTopic() == null ? null : super.getHelpTopic();
	}
}
