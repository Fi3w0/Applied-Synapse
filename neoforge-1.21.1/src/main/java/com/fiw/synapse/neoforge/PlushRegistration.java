package com.fiw.synapse.neoforge;

import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.state.BlockBehaviour;
import java.util.List;

import com.fiw.synapse.plush.Fi3w0PlushBlock;
import com.fiw.synapse.plush.PlushContent;
import com.fiw.synapse.plush.PufferfishPlushBlock;

import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.level.block.SoundType;

/** Registers the Fi3w0 and Pufferfish decorative plush blocks and their items. */
final class PlushRegistration {
	private static final String FI3W0 = "fi3w0_plush";
	private static final String PUFFERFISH = "pufferfish_plush";

	static void register() {
		var fi3w0 = Registers.BLOCKS.registerBlock(FI3W0, Fi3w0PlushBlock::new,
				BlockBehaviour.Properties.of().strength(0.8F).sound(SoundType.WOOL).noOcclusion());
		Registers.ITEMS.registerSimpleBlockItem(FI3W0, fi3w0, new Item.Properties().component(DataComponents.LORE,
				new ItemLore(List.of(Component.translatable("block.applied_synapse.fi3w0_plush.tooltip")
						.withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC)))));
		PlushContent.fi3w0Plush = fi3w0::get;

		var pufferfish = Registers.BLOCKS.registerBlock(PUFFERFISH, PufferfishPlushBlock::new,
				BlockBehaviour.Properties.of().strength(0.8F).sound(SoundType.WOOL).noOcclusion());
		Registers.ITEMS.registerSimpleBlockItem(PUFFERFISH, pufferfish);
		PlushContent.pufferfishPlush = pufferfish::get;
	}

	private PlushRegistration() {
	}
}
