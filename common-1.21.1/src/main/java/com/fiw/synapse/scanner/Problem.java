package com.fiw.synapse.scanner;

import com.fiw.synapse.core.scanner.ProblemBox;

import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;

/**
 * One problem found on a network: where it is, the device it is about and a short detail line
 * for the chat report (empty when the kind says it all).
 */
public record Problem(ResourceKey<Level> dimension, ProblemBox box, Component device, Component detail) {
}
