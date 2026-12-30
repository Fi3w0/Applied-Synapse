package com.fiw.synapse.client.p2p;

import com.fiw.synapse.client.compat.Tooltips;
import com.mojang.blaze3d.vertex.PoseStack;
import java.util.Optional;
import java.util.function.Consumer;

import org.jetbrains.annotations.Nullable;

import com.fiw.synapse.client.TextFit;
import com.fiw.synapse.client.ae.DeviceListScreen;
import com.fiw.synapse.client.ae.SyncedText;
import com.fiw.synapse.core.p2p.P2PFrequency;
import com.fiw.synapse.grid.PartTarget;
import com.fiw.synapse.p2p.P2PActionPayload;
import com.fiw.synapse.p2p.P2PEntry;
import com.fiw.synapse.p2p.P2PListPayload;
import com.fiw.synapse.p2p.P2PManagerMenu;

import com.fiw.synapse.client.compat.GuiGraphics;
import com.fiw.synapse.client.compat.Tooltip;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;

import appeng.api.parts.IPartHost;
import appeng.api.util.AEColor;
import appeng.client.gui.style.ScreenStyle;
import appeng.client.gui.widgets.AETextField;

/** The network's P2P tunnels by name and frequency, with the frequency and role of the chosen one. */
public final class P2PManagerScreen extends DeviceListScreen<P2PManagerMenu, P2PEntry> {
	private static final String KEY = "gui.applied_synapse.p2p_manager.";
	private static final int UNBOUND = 0xFF696D88;

	/** The tunnel the card was used on, until the list with it arrives. */
	@Nullable
	private PartTarget clicked = tunnelInFront();

	private final AETextField frequency;
	private final SyncedText frequencyText;
	private final Button rename;
	private final Button unbind;
	private final Button setOutput;
	private final Button moveInput;
	private final Button newInput;
	/** Move Input says why it is off. */
	private boolean frequencyTaken;

	public P2PManagerScreen(P2PManagerMenu menu, Inventory inventory, Component title, ScreenStyle style) {
		super(menu, inventory, title, style, KEY, P2PActionPayload.refresh(menu.containerId));
		rename = addAction("rename", words("rename"), this::renameSelected);
		unbind = action("unbind", "unbind", () -> withSelected(
				entry -> send(P2PActionPayload.unbind(menu.containerId, entry.target()))));
		frequency = addText("frequency", words("frequency"), Component.literal("A3F1"), 6);
		frequencyText = new SyncedText(frequency);
		setOutput = action("setOutput", "set_output", this::setOutputSelected);
		moveInput = action("moveInput", "move_input", () -> withSelected(entry -> typedFrequency()
				.filter(typed -> typed != P2PFrequency.UNBOUND)
				.ifPresent(typed -> send(P2PActionPayload.moveInput(menu.containerId, entry.target(), typed)))));
		newInput = action("newInput", "new_input", () -> withSelected(
				entry -> send(P2PActionPayload.newInput(menu.containerId, entry.target()))));
	}

	private Button action(String id, String name, Runnable action) {
		Button button = addAction(id, words(name), action);
		Tooltips.set(button, Tooltip.create(words(name + "_tip")));
		return button;
	}

	@Override
	protected P2PListPayload devices() {
		return menu.snapshot().get();
	}

	@Override
	protected Component rowTip(P2PEntry entry) {
		return words("row_tip", P2PFrequency.format(entry.frequency()));
	}

	private void withSelected(Consumer<P2PEntry> action) {
		P2PEntry entry = chosen();
		if (entry != null) {
			action.accept(entry);
		}
	}

	private Optional<Short> typedFrequency() {
		return P2PFrequency.parse(frequency.getValue());
	}

	@Override
	protected void choose(P2PEntry entry) {
		super.choose(entry);
		// An unbound tunnel keeps the last frequency in the field, ready for Set Output.
		if (entry.isBound() || typedFrequency().isEmpty()) {
			frequencyText.show(frequencyOf(entry));
		}
	}

	/** The cable part under the crosshair, as the game opens this screen: the player clicked it with the card. */
	@Nullable
	private static PartTarget tunnelInFront() {
		Minecraft game = Minecraft.getInstance();
		if (game.level == null || !(game.hitResult instanceof BlockHitResult hit) || hit.getType() == HitResult.Type.MISS
				|| !(game.level.getBlockEntity(hit.getBlockPos()) instanceof IPartHost host)) {
			return null;
		}
		var part = host.selectPartWorld(hit.getLocation());
		return part.part == null || part.side == null ? null
				: new PartTarget(game.level.dimension(), hit.getBlockPos().immutable(), part.side);
	}

	/** Using the card on a tunnel is about that tunnel: it starts out chosen. */
	private void chooseClicked() {
		if (clicked == null || !devices().online()) {
			return;
		}
		P2PEntry entry = devices().find(clicked);
		if (entry != null) {
			reveal(entry);
		}
		clicked = null;
	}

	private static String frequencyOf(P2PEntry entry) {
		return !entry.isBound() ? "" : P2PFrequency.format(entry.frequency());
	}

	private void renameSelected() {
		withSelected(entry -> send(P2PActionPayload.rename(menu.containerId, entry.target(), name.getValue())));
	}

	private void setOutputSelected() {
		withSelected(entry -> typedFrequency()
				.ifPresent(typed -> send(P2PActionPayload.setOutput(menu.containerId, entry.target(), typed))));
	}

	@Override
	protected void updateBeforeRender() {
		super.updateBeforeRender();
		chooseClicked();
		P2PEntry entry = chosen();
		boolean active = entry != null && devices().online();
		if (entry != null && entry.isBound()) {
			frequencyText.sync(frequencyOf(entry));
		}
		Optional<Short> typed = typedFrequency();
		boolean roles = devices().roleEditAvailable();
		frequency.setEditable(active);
		rename.active = active;
		unbind.active = active && entry.isBound() && (entry.output() || roles);
		setOutput.active = active && typed.isPresent() && (entry.output() || roles);
		boolean taken = active && typed.isPresent() && takenByAnotherType(entry, typed.get());
		moveInput.active = active && typed.isPresent() && typed.get() != P2PFrequency.UNBOUND && roles && !taken;
		if (taken != frequencyTaken) {
			frequencyTaken = taken;
			Tooltips.set(moveInput, Tooltip.create(words(taken ? "move_input_taken" : "move_input_tip")));
		}
		newInput.active = active && roles;
	}

	/** An input of another tunnel type has this frequency; its outputs could not link to {@code entry}. */
	private boolean takenByAnotherType(P2PEntry entry, short typed) {
		return typed != P2PFrequency.UNBOUND && devices().entries().stream()
				.anyMatch(other -> !other.output() && other.frequency() == typed && other.item() != entry.item());
	}

	@Override
	public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
		if ((keyCode == 257 || keyCode == 335) && getFocused() == name) {
			renameSelected();
			return true;
		}
		if ((keyCode == 257 || keyCode == 335) && getFocused() == frequency) {
			setOutputSelected();
			return true;
		}
		return super.keyPressed(keyCode, scanCode, modifiers);
	}

	@Override
	protected void drawRow(GuiGraphics g, P2PEntry entry, int x, int y, int width) {
		g.renderItem(new ItemStack(entry.item()), x + 1, y);
		// The frequency in AE2's four colours, like a Memory Card shows it.
		g.fill(x + 20, y + 3, x + 41, y + 13, 0xFF413F54);
		for (int i = 0; i < 4; i++) {
			int color = !entry.isBound() ? UNBOUND
					: 0xFF000000 | AEColor.values()[P2PFrequency.nibble(entry.frequency(), i)].mediumVariant;
			g.fill(x + 21 + i * 5, y + 4, x + 25 + i * 5, y + 12, color);
		}
		g.drawString(font, P2PFrequency.format(entry.frequency()), x + 45, y + 4, text(), false);
		// Every new tunnel counts as an input in AE2: without a frequency that tells nothing.
		if (entry.isBound()) {
			g.drawString(font, words(entry.output() ? "role_out" : "role_in"), x + 73, y + 4, text(),
					false);
		}

		boolean broken = entry.output() && entry.isBound() && !entry.hasMatchingInput();
		Component status = linkStatus(entry);
		int statusX = x + width - 3 - font.width(status);
		g.drawString(font, status, statusX, y + 4, broken ? error() : text(), false);
		g.drawString(font, TextFit.cut(font, Component.literal(entry.displayName()), statusX - x - 102), x + 97, y + 4, text(),
				false);
	}

	private Component linkStatus(P2PEntry entry) {
		if (!entry.isBound()) {
			return words("link.unbound");
		}
		if (!entry.output()) {
			return words("link.outputs", entry.linkedOutputs());
		}
		return words(entry.hasMatchingInput() ? "link.linked" : "link.no_input");
	}

	@Override
	public void drawFG(PoseStack poses, int offsetX, int offsetY, int mouseX, int mouseY) {
		GuiGraphics g = new GuiGraphics(poses);
		drawLabels(g, "edit_name", "edit_freq");
	}
}
