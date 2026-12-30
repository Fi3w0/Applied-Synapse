package com.fiw.synapse.core.integration;

/** Nearest untrusted player spotted near a guarded ME network. */
public record IntrusionAlert(String intruderName, int x, int y, int z) {
}
