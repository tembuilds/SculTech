package dev.scultech.client.hud;

import dev.scultech.client.WarmUp;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;

/** The three keys and everything drawn on the screen. */
public final class HudClient {
    public static void register(IEventBus modBus) {
        modBus.addListener(Keys::register);
        modBus.addListener(FormHud::layers);
        NeoForge.EVENT_BUS.addListener(Keys::tick);
        NeoForge.EVENT_BUS.addListener(FormHud::tick);
    }

    /** See {@link WarmUp}. */
    public static void preload() {
        WarmUp.classes(Slots.class, VeinPanel.class, StrandHud.class, Tiny.class, TechPanel.class, PlainPanel.class);
    }

    private HudClient() {}
}
