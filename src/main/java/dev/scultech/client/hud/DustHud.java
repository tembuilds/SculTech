package dev.scultech.client.hud;

import dev.scultech.ability.DustForm;
import dev.scultech.client.ability.AbilityEffects;
import dev.scultech.client.ability.DustView;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;

/** Under the crosshair: how long they stay dust. Red in the last seconds, and says what is about to happen. */
final class DustHud {
    private static final int HALF = 30, DOWN = 16;

    static void draw(GuiGraphicsExtractor graphics) {
        LocalPlayer player = FormHud.viewer();
        if (player == null || !DustForm.is(player)) return;
        float partial = graphics.deltaTracker().getGameTimeDeltaPartialTick(false), left = Math.min(DustForm.ticks(), Math.max(0F, AbilityEffects.dustLeft(player.getId(), partial)));
        boolean late = left <= DustView.WARNING * 20;
        int x = graphics.guiWidth() / 2, y = graphics.guiHeight() / 2 + DOWN;
        int colour = late ? TechPanel.RED : FormHud.theme(dev.scultech.registry.ModAttachments.form(player));
        if (late && !FormHud.calm()) colour = ARGB.srgbLerp(0.5F + 0.5F * Mth.cos(left * Mth.TWO_PI / 10F), colour, 0xFFFFFFFF);
        graphics.fill(x - HALF - 1, y - 1, x + HALF + 1, y + 3, 0xC0080A0D);
        graphics.fill(x - HALF, y, x - HALF + Math.round(2 * HALF * left / DustForm.ticks()), y + 2, colour);
        String text = I18n.get(late ? "hud.scultech.dust.end" : "hud.scultech.dust", String.format(java.util.Locale.ROOT, "%.1f", left / 20F));
        int half = Tiny.width(text) / 2;
        graphics.fill(x - half - 1, y + 4, x + half + 2, y + 11, 0xC0080A0D);
        Tiny.draw(graphics, text, x - half, y + 5, colour);
    }

    private DustHud() {}
}
