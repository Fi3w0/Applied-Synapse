package com.fiw.synapse.terminal;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Function;
import java.util.function.Supplier;

import org.jetbrains.annotations.Nullable;

import com.fiw.synapse.emitter.BoundedEmitter;

import net.minecraft.world.inventory.MenuType;

import appeng.items.parts.PartItem;
import appeng.parts.AEBasePart;

/** Registry holders for the ME Emitter Terminal, filled by the loader module. */
public final class TerminalContent {
	public static Supplier<PartItem<EmitterTerminalPart>> emitterTerminal;
	public static Supplier<MenuType<EmitterTerminalMenu>> emitterMenu;

	/** Finds the level emitters with two bounds of other mods. Each returns null for any other part. */
	public static final List<Function<AEBasePart, @Nullable BoundedEmitter>> OTHER_EMITTERS = new CopyOnWriteArrayList<>();

	private TerminalContent() {
	}
}
