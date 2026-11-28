package com.parshwa.universalconnect.platform;

/**
 * Loader / version facts known at compile time. Grow this into the platform abstraction
 * (render adapter, keybind registration, config dir, ...) so that no other package needs
 * Stonecutter conditionals.
 */
public final class Platform {
    /** "fabric" or "neoforge". */
    public static final String LOADER = /*$ loader*/ "neoforge";

    private Platform() {}
}
