package dev.scultech.visualtest;

import dev.scultech.form.FormState;
import dev.scultech.form.FormType;
import dev.scultech.form.Scene;
import dev.scultech.form.SceneType;
import dev.scultech.registry.ModAttachments;
import java.util.Locale;
import java.util.Optional;
import net.minecraft.server.level.ServerPlayer;

/** Finds the script to run: "bash photo.sh rivet" runs dev.scultech.visualtest.scripts.Rivet.create(). */
public final class SculTechScript {
    private SculTechScript() {}

    static Script create() {
        String name = System.getProperty("scultech.visualtest.script", "rivet");
        String type = "dev.scultech.visualtest.scripts." + name.substring(0, 1).toUpperCase(Locale.ROOT) + name.substring(1);
        try {
            return (Script) Class.forName(type).getMethod("create").invoke(null);
        } catch (ReflectiveOperationException e) {
            throw new IllegalArgumentException("no script " + type, e);
        }
    }

    /** Freezes the player's scene at one frame, without any machine. Null for worn: a scene that wears nothing. */
    public static void freeze(ServerPlayer player, @org.jspecify.annotations.Nullable FormType worn, SceneType type, float frame) {
        FormState state = ModAttachments.form(player).withWorn(Optional.ofNullable(worn)).withScene(Optional.of(
                new Scene(type, player.level().getGameTime(), frame, 0F, player.position(), 0F, Optional.empty(), 1)));
        ModAttachments.setForm(player, state);
    }

    /** Worn and settled. */
    public static void wear(ServerPlayer player, FormType worn) {
        ModAttachments.setForm(player, ModAttachments.form(player).withWorn(Optional.of(worn)).withScene(Optional.empty()));
    }
}
