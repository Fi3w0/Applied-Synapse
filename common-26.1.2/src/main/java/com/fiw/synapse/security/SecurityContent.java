package com.fiw.synapse.security;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.function.Supplier;
import java.util.function.UnaryOperator;

import com.fiw.synapse.core.security.SecuritySettings;

import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;

import appeng.api.networking.IGridNode;

/** Registered objects and settings of the ME Security Station. The loader module fills these in. */
public final class SecurityContent {
	public static Supplier<Block> block;
	public static Supplier<BlockEntityType<SecurityStationBlockEntity>> blockEntity;
	public static Supplier<MenuType<StationMenu>> menu;
	public static Supplier<SecuritySettings> settings = () -> SecuritySettings.DEFAULT;
	public static Predicate<Player> isMachinePlacer = player -> false;
	/** The mods built on AE2. Their items may take apart or change network devices, like AE2's own. */
	public static Set<String> ae2Addons = Set.of();
	/** The cable part an item puts down when it is not that part's own item, or the item itself. */
	public static UnaryOperator<ItemStack> placedPart = stack -> stack;

	/** The links a device of another mod keeps to places far away. {@link LinkRestorer} knows AE2's own. */
	public static final List<Function<IGridNode, List<RemoteLink>>> REMOTE_LINKS = new ArrayList<>();

	private SecurityContent() {
	}
}
