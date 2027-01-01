package dev.scultech.client;

import dev.scultech.SculTech;
import dev.scultech.client.hud.HudClient;
import dev.scultech.client.render.FormRenderers;
import dev.scultech.client.render.ThreatSense;
import dev.scultech.client.render.scultech.ScultechBody;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;

/**
 * Textures that are in no atlas are read from the disk when they are first drawn, and classes are loaded when they are first used. For a symbiote all of that fell
 * into the first moments of the first bond of a session, which stood still for it. Now it happens while a world is entered. Measured with the picture script bondFrames.
 */
public final class WarmUp {
    private static boolean done;

    static void run(ClientPlayerNetworkEvent.LoggingIn event) {
        if (done) return;
        done = true;
        FormRenderers.SYMBIOTE.preload(event.getPlayer());
        ScultechBody.preload();
        HudClient.preload();
        ThreatSense.tick(event.getPlayer());
    }

    /** Loads them for good. Costs nothing for one that is loaded already. */
    public static void textures(List<Identifier> textures) {
        textures.forEach(Minecraft.getInstance().getTextureManager()::getTexture);
    }

    /** With everything that is set up once in them. */
    public static void classes(Class<?>... classes) {
        for (Class<?> each : classes) {
            try {
                Class.forName(each.getName(), true, each.getClassLoader());
            } catch (ClassNotFoundException e) {
                SculTech.LOGGER.warn("Not loaded ahead: {}", each, e);
            }
        }
    }

    private WarmUp() {}
}
