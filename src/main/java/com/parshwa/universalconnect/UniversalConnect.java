package com.parshwa.universalconnect;

import com.parshwa.universalconnect.platform.Platform;
import net.minecraft.resources.ResourceLocation;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Loader-independent entry point. Loader entrypoints in {@code loader.fabric} / {@code loader.neoforge}
 * only forward here; everything else is built on top of {@link #init()}.
 */
public final class UniversalConnect {
    public static final String MOD_ID = "universalconnect";
    public static final String NAME = "Universal Connect";
    public static final String VERSION = /*$ mod_version*/ "0.1.0";
    public static final String MINECRAFT = /*$ minecraft*/ "1.21.1";
    public static final Logger LOGGER = LoggerFactory.getLogger(NAME);

    private UniversalConnect() {}

    /** Called once on the client by the active loader's entrypoint. */
    public static void init() {
        LOGGER.info("{} {} loaded on {} for Minecraft {}", NAME, VERSION, Platform.LOADER, MINECRAFT);
    }

    /** Namespaced id. Stonecutter rewrites ResourceLocation -> Identifier on 1.21.11+. */
    public static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(MOD_ID, path);
    }
}
