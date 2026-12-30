package com.fiw.synapse.neoforge.clienttest;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import com.fiw.synapse.core.filter.Rule;
import com.fiw.synapse.core.filter.RuleFilter;
import com.fiw.synapse.core.filter.RuleKind;
import com.fiw.synapse.encrypted.CellOwner;
import com.fiw.synapse.encrypted.EncryptedCellItem;
import com.fiw.synapse.encrypted.EncryptedContent;
import com.fiw.synapse.filter.FilterContent;
import com.fiw.synapse.filter.RuleFilterItem;
import com.fiw.synapse.grid.GridLink;
import com.fiw.synapse.p2p.P2PContent;
import com.fiw.synapse.p2p.P2PManagerCardItem;
import com.fiw.synapse.ring.MeRingItem;
import com.fiw.synapse.ring.RingContent;
import com.fiw.synapse.scanner.ScannerContent;

import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

import com.mojang.blaze3d.platform.InputConstants;

import appeng.core.definitions.AEItems;

/**
 * The tooltips of items that have been used, in the smallest window: linked far away, owned by the
 * longest name, or full of the longest rules.
 */
final class UsedItemTooltipsScenario implements ClientScenario {
	private static final int FIRST = 9;
	private static final BlockPos FAR = new BlockPos(-29_999_999, -64, -29_999_999);

	/** An item, and what its tooltip must say beside what it says when new. */
	private record Used(String name, ItemStack stack, Component line) {
	}

	@Override
	public String name() {
		return "item_tooltips_used";
	}

	@Override
	public void run(TestClient test) {
		List<Used> items = new ArrayList<>();
		test.onServer(server -> items.addAll(plain()));
		int width = test.client(() -> test.minecraft.getWindow().getWidth());
		int height = test.client(() -> test.minecraft.getWindow().getHeight());
		try {
			SmallWindowScenario.resize(test, 640, 480);
			test.onServer(server -> {
				var inventory = PartRig.player(server).getInventory();
				for (int i = 0; i < items.size(); i++) {
					inventory.setItem(FIRST + i, items.get(i).stack());
				}
			});
			test.waitTicks(10);
			test.input.key(InputConstants.KEY_E);
			test.waitClient("the inventory", () -> test.minecraft.gui.screen() instanceof InventoryScreen);
			for (int i = 0; i < items.size(); i++) {
				int slot = FIRST + i;
				int[] at = test.client(() -> {
					var screen = (InventoryScreen) test.minecraft.gui.screen();
					var place = screen.getMenu().getSlot(slot);
					return new int[] { screen.getLeftPos() + place.x + 8, screen.getTopPos() + place.y + 8 };
				});
				test.input.move(at[0], at[1]);
				test.waitTicks(2);
				test.screenshot(items.get(i).name());
				RuleStatesScenario.expect(test, items.get(i).line());
			}
			ScreenChecks.close(test);
		} finally {
			SmallWindowScenario.resize(test, width, height);
		}
	}

	private static List<Used> plain() {
		ItemStack cell = EncryptedCellItem.seal(AEItems.ITEM_CELL_256K.stack());
		cell.set(EncryptedContent.owner.get(), new CellOwner(UUID.randomUUID(), "ANameOf16Letters"));
		ItemStack manager = new ItemStack(P2PContent.managerCard.get());
		P2PManagerCardItem.setBinding(manager, new GridLink(Level.OVERWORLD, FAR));
		ItemStack scanner = new ItemStack(ScannerContent.scanner.get());
		scanner.set(ScannerContent.link.get(), new GridLink(Level.OVERWORLD, FAR));
		ItemStack ring = new ItemStack(RingContent.ring.get());
		MeRingItem.cards(ring).setItemDirect(MeRingItem.BATTERY_SLOT, new ItemStack(RingContent.creativeEnergyCard.get()));
		ItemStack filter = new ItemStack(FilterContent.item.get());
		List<Rule> rules = new ArrayList<>();
		for (int i = 0; i < RuleFilter.MAX_RULES; i++) {
			rules.add(Rule.of(RuleKind.TAG, ("#c:storage_blocks/a_tag_with_a_long_name_" + i + "/").repeat(Rule.MAX_TEXT).substring(0, Rule.MAX_TEXT),
					i % 2 == 0));
		}
		RuleFilterItem.setFilter(filter, new RuleFilter(rules, true));
		return List.of(
				new Used("cell", cell, Component.translatable("item.applied_synapse.encrypted_cell.owner",
						"ANameOf16Letters")),
				new Used("p2p_manager", manager, Component.translatable("item.applied_synapse.p2p_manager_card.bound",
						FAR.getX(), FAR.getY(), FAR.getZ())),
				new Used("scanner", scanner, Component.translatable("item.applied_synapse.network_scanner.linked",
						FAR.getX(), FAR.getY(), FAR.getZ())),
				new Used("ring", ring, Component.translatable("item.applied_synapse.me_ring.creative")),
				new Used("filter", filter, Component.translatable("item.applied_synapse.rule_filter.else_allow")));
	}
}
