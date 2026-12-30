package com.fiw.synapse.fabric;

import java.util.List;

import org.jetbrains.annotations.Nullable;

import com.fiw.synapse.plush.Fi3w0PlushBlock;
import com.fiw.synapse.plush.PlushContent;
import com.fiw.synapse.plush.PufferfishPlushBlock;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.Material;

/** Registers the Fi3w0 and Pufferfish decorative plush blocks and their items. */
final class PlushRegistration {
	private static final String FI3W0 = "fi3w0_plush";
	private static final String PUFFERFISH = "pufferfish_plush";

	static void register() {
		var fi3w0 = Registers.BLOCKS.register(FI3W0, () -> new Fi3w0PlushBlock(
				BlockBehaviour.Properties.of(Material.WOOL).strength(0.8F).sound(SoundType.WOOL).noOcclusion()));
		Registers.ITEMS.register(FI3W0, () -> new BlockItem(fi3w0.get(), Registers.inTab()) {
			@Override
			public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip,
					TooltipFlag flag) {
				tooltip.add(Component.translatable("block.applied_synapse.fi3w0_plush.tooltip")
						.withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
			}
		});
		PlushContent.fi3w0Plush = fi3w0::get;

		var pufferfish = Registers.BLOCKS.register(PUFFERFISH, () -> new PufferfishPlushBlock(
				BlockBehaviour.Properties.of(Material.WOOL).strength(0.8F).sound(SoundType.WOOL).noOcclusion()));
		Registers.ITEMS.register(PUFFERFISH, () -> new BlockItem(pufferfish.get(), Registers.inTab()));
		PlushContent.pufferfishPlush = pufferfish::get;
	}

	private PlushRegistration() {
	}
}
