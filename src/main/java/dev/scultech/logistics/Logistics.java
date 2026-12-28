package dev.scultech.logistics;

import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;

public final class Logistics {
    public static void register(IEventBus modBus) {
        NodeThings.register(modBus);
        NodeMenus.register(modBus);
        Pipes.register(modBus);
        Ichor.register(modBus);
        Flow.register(modBus);
        NodeSigns.register(modBus);
        SculkCoil.register(modBus);
        NeoForge.EVENT_BUS.addListener(Nodes::chunkLoaded);
        NeoForge.EVENT_BUS.addListener(Networks::loggedIn);
    }

    private Logistics() {}
}
