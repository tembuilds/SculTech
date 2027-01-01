package dev.scultech.client.gui;

import dev.scultech.ModConfig;
import dev.scultech.cradle.SymbioteItem;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import dev.scultech.client.render.FormRenderers;
import dev.scultech.client.render.FormVisual;
import dev.scultech.form.Genome;
import dev.scultech.form.FormStat;
import dev.scultech.form.FormType;
import dev.scultech.form.Strain;
import dev.scultech.form.SuitPaint;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.util.Mth;
import net.minecraft.util.Util;
import net.minecraft.world.entity.EntityTypes;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** The player in a strand they need not have, turning slowly. Needs nothing of the strand but its form, so later ones work by themselves. */
public final class StrandPreview {
    /** Degrees each second. */
    private static final float SPEED = 24F;
    private static final int WARNING = 0xFFE0826A;

    /** @param size pixels for one block; a player is almost two of them high, and what grows on the back needs room */
    public static void draw(GuiGraphicsExtractor graphics, Strain strain, int colour, int x0, int y0, int x1, int y1, float size) {
        float age = Util.getMillis() % 3_600_000 / 50F;
        draw(graphics, new FormVisual(strain.form(), new Genome(strain, 1, colour), null, 0F, 4, age, 0F, SuitPaint.NONE, false, show(age)), x0, y0, x1, y1, size);
    }

    /** The player in the suit that both halves make. */
    public static void suit(GuiGraphicsExtractor graphics, int x0, int y0, int x1, int y1, float size) {
        draw(graphics, new FormVisual(FormType.SCULTECH, null, null, 0F, 4, Util.getMillis() % 3_600_000 / 50F, 0F, SuitPaint.NONE, false, 0F), x0, y0, x1, y1, size);
    }

    private static void draw(GuiGraphicsExtractor graphics, FormVisual visual, int x0, int y0, int x1, int y1, float size) {
        // Made from nothing: neither armour, items nor what the player is doing right now may show.
        AvatarRenderState state = new AvatarRenderState();
        state.entityType = EntityTypes.PLAYER;
        state.id = -1;
        state.skin = Minecraft.getInstance().player.getSkin();
        state.showCape = false;
        state.boundingBoxWidth = 0.6F;
        state.boundingBoxHeight = 1.8F;
        state.eyeHeight = 1.62F;
        state.ageInTicks = visual.age();
        state.bodyRot = 180F + visual.age() / 20F * SPEED;
        state.setRenderData(FormVisual.KEY, visual);
        if (visual.genome() != null) FormRenderers.SYMBIOTE.still(state, visual);
        FormRenderers.of(visual).extract(state, visual);
        graphics.entity(state, size, new Vector3f(0F, 1.02F, 0F), new Quaternionf().rotateZ((float) Math.PI).rotateX(0.12F), new Quaternionf().rotateX(0.12F), x0, y0, x1, y1);
    }

    /** Those that can open do so now and then. */
    private static float show(float age) {
        return Math.clamp(2.2F * Mth.sin(age * 0.06F) - 1F, 0F, 1F);
    }

    /** What the strand can do, for a tooltip. */
    public static List<Component> abilities(Strain strain, int colour) {
        String key = "gui.scultech.strain." + strain.getSerializedName() + ".";
        List<Component> lines = new ArrayList<>();
        lines.add(SymbioteItem.name(strain).copy().withColor(colour));
        lines.add(Component.translatable(key + "short").withStyle(ChatFormatting.GRAY));
        Component strike = Component.keybind("key.scultech.strike");
        ModConfig.Synced config = ModConfig.SYNCED;
        switch (strain) {
            case HOWLER -> {
                lines.add(Component.translatable(key + "1", strike, FormStat.plain(config.blastRange.get()), FormStat.plain(config.blastDamage.get())));
                if (config.keenEars.get() > 0) lines.add(Component.translatable(key + "2", FormStat.plain(config.keenEars.get())));
            }
            case BROOD -> {
                lines.add(Component.translatable(key + "1", strike, config.callSeconds.get(), config.callMost.get()));
                if (config.bloom.get() > 0) lines.add(Component.translatable(key + "2", config.bloom.get()));
            }
            case GRAPPLER -> {
                lines.add(Component.translatable(key + "1", strike, FormStat.plain(config.strikeDamage.get())));
                lines.add(Component.translatable(key + "2", FormStat.plain(config.blockReach.get())));
                lines.add(Component.translatable(key + "3"));
            }
            default -> {
                lines.add(Component.translatable(key + "1", strike));
                lines.add(Component.translatable(key + "2"));
            }
        }
        lines.add(Component.translatable("gui.scultech.strain.both", Component.keybind("key.scultech.move"), Component.keybind("key.sneak")));
        lines.add(Component.translatable(key + "weak").withColor(WARNING));
        lines.add(Component.translatable("gui.scultech.strain.both.weak").withColor(WARNING));
        return lines;
    }

    private StrandPreview() {}
}
