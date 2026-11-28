package com.parshwa.universalconnect.loader.neoforge;

//? if neoforge {
import com.parshwa.universalconnect.UniversalConnect;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;

// Client-only mod: never loaded on dedicated servers.
@Mod(value = UniversalConnect.MOD_ID, dist = Dist.CLIENT)
public final class UniversalConnectNeoForge {
    public UniversalConnectNeoForge(IEventBus modBus, ModContainer container) {
        UniversalConnect.init();
    }
}
//?}
