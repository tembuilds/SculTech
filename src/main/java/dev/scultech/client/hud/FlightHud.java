package dev.scultech.client.hud;

import dev.scultech.ModConfig;
import dev.scultech.ability.Abilities;
import dev.scultech.ability.Cutter;
import dev.scultech.client.ability.CutterBeam;
import dev.scultech.client.flight.FlightControl;
import dev.scultech.client.flight.FlightView;
import dev.scultech.form.Flight;
import dev.scultech.form.FlightMode;
import dev.scultech.form.FormType;
import dev.scultech.form.Forms;
import dev.scultech.registry.ModAttachments;
import java.util.Locale;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;

/** While a Starling or SILT flies: how much longer and how fast, beside the power number of the panel, and a beep when the power gets low or is cut. */
final class FlightHud {
    /** How little energy is left. */
    enum Level { FINE, LOW, LAST, EMPTY }

    /** Width of the plate, as painted. */
    private static final int PLATE = 50;

    private static Level level = Level.FINE;
    /** Ticks since the last beep. */
    private static int quiet;

    private FlightHud() {}

    static Level level(LocalPlayer player) {
        if (player.hasInfiniteMaterials()) return Level.FINE;
        float percent = Flight.charge(player) * 100F;
        return percent <= 0F ? Level.EMPTY : percent <= ModConfig.SYNCED.lastPower.get() ? Level.LAST : percent <= ModConfig.SYNCED.lowPower.get() ? Level.LOW : Level.FINE;
    }

    static void tick(LocalPlayer player) {
        FlightMode mode = FlightControl.mode(player);
        if (!ModAttachments.form(player).flies() || !ModAttachments.form(player).ready()) {
            level = Level.EMPTY; // putting on an empty one is no news
            return;
        }
        Level now = level(player);
        quiet++;
        boolean worse = now.ordinal() > level.ordinal() && now != Level.EMPTY;
        if (worse || now == Level.LAST && mode.flying() && quiet >= 20 || mode == FlightMode.SINK && quiet >= 20) {
            quiet = 0;
            float pitch = mode == FlightMode.SINK ? 0.7F : now == Level.LAST ? 1.5F : 1.2F;
            player.level().playLocalSound(player, SoundEvents.NOTE_BLOCK_BIT.value(), SoundSource.PLAYERS, 0.5F, pitch);
        }
        level = now;
    }

    /** Seconds until nothing is left if they go on like this, -1 = forever. */
    private static float left(LocalPlayer player, FlightMode mode) {
        ModConfig.Synced config = ModConfig.SYNCED;
        double cost = config.flyer(Flight.suit(player)).worn().get() + Flight.cost(player, mode) + (CutterBeam.on(player) ? Cutter.cost(player) : 0);
        cost *= config.energyCost.get();
        return player.hasInfiniteMaterials() || cost <= 0 ? -1F : (float) (ModAttachments.vitals(player).energy() / cost / 20);
    }

    static String clock(float seconds) {
        int whole = Math.min(5999, Mth.floor(seconds));
        return whole / 60 + ":" + String.format(Locale.ROOT, "%02d", whole % 60);
    }

    /**
     * Part of the panel at x, y: the time left on the line of the power, the speed below it. Left of the panel, or on top of it in a small window.
     *
     * @param plain without the painted plate
     */
    static void beside(GuiGraphicsExtractor graphics, LocalPlayer player, int x, int y, boolean plain) {
        FlightMode mode = FlightControl.mode(player);
        if (!mode.flying()) return;
        FormType suit = ModAttachments.form(player).worn().orElse(FormType.STARLING);
        boolean room = x - PLATE - 2 >= 0, silt = suit == FormType.SILT;
        int left = room ? x - PLATE - 2 : x - 1, top = room ? y : y - 21;
        if (plain) graphics.fill(left, top, left + PLATE, top + 20, 0xE0101317);
        else FormHud.sprite(graphics, silt ? "readout_silt" : suit == FormType.SCULTECH ? "readout" : "readout_starling", left, top, PLATE, 20, -1);
        Level now = level(player);
        float seconds = left(player, mode);
        int colour = plain ? 0xFFFFFFFF : TechPanel.light(player, silt ? TechPanel.LIME : suit == FormType.SCULTECH ? TechPanel.AMBER : TechPanel.VIOLET);
        TechPanel.line(graphics, seconds < 0F ? "-:--" : clock(seconds), I18n.get("hud.scultech.flight.left"), left, top + 2, now == Level.LAST ? TechPanel.RED : now == Level.LOW ? TechPanel.AMBER : colour, top + 4);
        TechPanel.line(graphics, String.format(Locale.ROOT, "%.0f", FlightView.pace()), I18n.get("hud.scultech.flight.speed"), left, top + 11, mode == FlightMode.BOOST ? 0xFFFFFFFF : colour, top + 13);
    }
}
