package dev.scultech.client.render.symbiote;

import static dev.scultech.client.render.symbiote.Phase.keys;

import dev.scultech.SculTech;
import dev.scultech.client.render.FormVisual;
import dev.scultech.client.render.rivet.Ease;
import dev.scultech.form.SceneType;
import dev.scultech.registry.ModAttachments;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterHudLayersEvent;
import net.neoforged.neoforge.client.gui.VanillaHudLayers;

/** What it does to your eyes. First person only: veins from the corners, three laces, dark, and then it opens them again. */
@EventBusSubscriber(modid = SculTech.MODID, value = Dist.CLIENT)
final class SymbioteScreen {
    static final Identifier VEINS = SculTech.id("textures/gui/symbiote_veins.png");
    private static final int STAGES = 8, TEXELS = 128, DARK = 0xFF04080B;

    @SubscribeEvent
    static void register(RegisterHudLayersEvent event) {
        event.registerAbove(VanillaHudLayers.CROSSHAIR, SculTech.id("symbiote_eyes"), SymbioteScreen::render);
    }

    private static void render(GuiGraphicsExtractor graphics) {
        Minecraft minecraft = Minecraft.getInstance();
        if (!(minecraft.getCameraEntity() instanceof Player player) || !minecraft.options.getCameraType().isFirstPerson()) return;
        float partial = graphics.deltaTracker().getGameTimeDeltaPartialTick(false);
        FormVisual visual = FormVisual.of(ModAttachments.form(player), player.level().getGameTime(), partial, player.tickCount + partial, 0F, 0F);
        if (visual == null || visual.scene() == null || visual.genome() == null && !visual.in(SceneType.SEVERANCE)) return;
        boolean calm = SymbioteRenderer.calm();
        int colour = SymbioteRenderer.colour(visual);
        float f = visual.frame();
        switch (visual.sceneType()) {
            case SYMBIOTE_MANIFEST -> manifest(graphics, f, colour, calm, 0F);
            case SYMBIOTE_FIRST_BOND -> {
                manifest(graphics, f - 30F, colour, calm, keys(f, 11, 0F, 13, 0.2F, 17, 0.16F, 18.5F, 0.34F, 22, 0.28F, 23.5F, 0.46F, 27, 0.4F, 28.5F, 0.55F, 60, 0.5F, 66, 0F));
                // The hit: dark from below, gone in a moment.
                float hit = Ease.between(f, 9.4F, 10.6F) * (1F - Ease.smooth(Ease.between(f, 11F, 17F)));
                if (hit > 0F) lids(graphics, 0F, 0.62F * hit, 31, 0F, colour);
            }
            case SYMBIOTE_RETRACT -> {
                corners(graphics, keys(f, 0, 0.35F, 3, 0.8F, 13, 0F), colour, calm);
                // It lets go of the eyes: they fall shut once, then the skin slides off upwards.
                lids(graphics, keys(f, 1, 0F, 3.4F, 0.56F, 4.6F, 0.56F, 9, 0F), keys(f, 1, 0F, 3.4F, 0.5F, 4.4F, 0.5F, 7, 0F), 17, keys(f, 3, 0F, 5, calm ? 0.35F : 0.8F, 9, 0F), colour);
            }
            case SEVERANCE -> {
                float torn = keys(f, 0, 0F, 6, 0.85F, 40, 0.3F, 60, 0.35F, 80, 0F);
                corners(graphics, torn, colour, calm);
                float faint = keys(f, 40, 0F, 78, 0.45F, 82, 0.5F, 92, 0F);
                wash(graphics, DARK, faint * (calm ? 0.6F : 0.75F + 0.25F * Mth.sin(f * 0.6F)));
                float shut = keys(f, 80, 0F, 82.5F, 0.6F, 85, 0.6F, 91, 0F); // and out for a moment
                lids(graphics, shut, shut, 5, 0F, colour);
            }
            case REFUSE_SUIT -> corners(graphics, 0.5F * SymbiotePose.bump(f, 20F, 9F), colour, calm);
            default -> { }
        }
    }

    private static void manifest(GuiGraphicsExtractor graphics, float t, int colour, boolean calm, float veins) {
        veins = Math.max(veins, keys(t, 18, 0F, 24, 0.3F, 33, 0.75F, 40, 1F, 44.5F, 1F, 49.5F, 0F));
        corners(graphics, veins, colour, calm);
        if (t < 34F) return;
        if (t < 44F) {
            // Skin from above and below, a jerk with every lace.
            float close = keys(t, 34.6F, 0F, 36, 0.14F, 37.6F, 0.15F, 39, 0.28F, 40.4F, 0.3F, 41.3F, 0.8F);
            lids(graphics, close, close, 3, calm ? 0.3F : 0.6F, colour);
            for (int i = 0; i < 3 && t < 41.6F; i++) lace(graphics, i, t - 35F - 3F * i, colour, calm);
            return;
        }
        // Torn open, one uneven blink at 47.
        float open = calm ? Ease.smooth(Ease.between(t, 44F, 47F)) : Ease.out(Ease.between(t, 44F, 45.8F));
        float blink = calm ? 0F : SymbiotePose.bump(t, 47.3F, 0.9F);
        float upper = Math.max(0.62F * (1F - open), 0.4F * blink), lower = Math.max(0.62F * (1F - open), 0.24F * blink);
        // The world through new eyes for a moment.
        wash(graphics, 0xFF000000 | colour, (calm ? 0.1F : 0.24F) * (1F - Ease.smooth(Ease.between(t, 44.6F, 49.8F))));
        lids(graphics, upper, lower, 11, calm ? 0.4F : 1F, colour);
    }

    private static void wash(GuiGraphicsExtractor graphics, int colour, float strength) {
        if (strength > 0.01F) graphics.fill(0, 0, graphics.guiWidth(), graphics.guiHeight(), ARGB.color(Math.min(1F, strength), colour & 0xFFFFFF));
    }

    /** Every corner grows at its own pace. */
    private static void corners(GuiGraphicsExtractor graphics, float reach, int colour, boolean calm) {
        if (reach <= 0.01F) return;
        int w = graphics.guiWidth(), h = graphics.guiHeight();
        for (int i = 0; i < 4; i++) {
            boolean right = (i & 1) == 1, bottom = i > 1;
            float mine = Math.clamp(reach * new float[] {1F, 0.82F, 0.9F, 1.05F}[i], 0F, 1F) * STAGES;
            int size = (int) (h * new float[] {0.78F, 0.7F, 0.72F, 0.84F}[i]) , x = right ? w - size : 0, y = bottom ? h - size : 0;
            int stage = Math.min(STAGES - 1, Mth.ceil(mine) - 1);
            float fresh = Math.min(1F, mine - stage);
            // The stage before underneath, the new one coming in over it.
            if (stage > 0) corner(graphics, x, y, size, right, bottom, stage - 1, 1F, colour, 0F);
            corner(graphics, x, y, size, right, bottom, stage, fresh, colour, calm ? 0.55F : 0.75F + 0.25F * Mth.sin(reach * 40F + i));
        }
    }

    private static void corner(GuiGraphicsExtractor graphics, int x, int y, int size, boolean right, boolean bottom, int stage, float alpha, int colour, float glow) {
        float u = stage * TEXELS + (right ? TEXELS : 0), v = bottom ? TEXELS : 0;
        int across = right ? -TEXELS : TEXELS, down = bottom ? -TEXELS : TEXELS;
        graphics.blit(GuiPipeline.TEXTURED, VEINS, x, y, u, v, size, size, across, down, STAGES * TEXELS, 2 * TEXELS, ARGB.white(alpha));
        if (glow > 0F) graphics.blit(GuiPipeline.TEXTURED, VEINS, x, y, u, v + TEXELS, size, size, across, down, STAGES * TEXELS, 2 * TEXELS, ARGB.color(alpha * glow, colour));
    }

    /** upper, lower: share of the screen that is covered from above and below, with a torn edge and a glowing rim. */
    private static void lids(GuiGraphicsExtractor graphics, float upper, float lower, int seed, float rim, int colour) {
        if (upper <= 0.001F && lower <= 0.001F) return;
        int w = graphics.guiWidth(), h = graphics.guiHeight(), step = Math.max(3, h / 60);
        for (int x = 0; x < w; x += step) {
            float across = (x + step * 0.5F) / w * 2F - 1F;
            // Narrow at the ends like an eye, ragged everywhere.
            float shape = 0.2F * across * across, ragged = 0.55F * wave(across * 9F, seed) + 0.45F * wave(across * 31F, seed + 7);
            for (int side = 0; side < 2; side++) {
                float cover = side == 0 ? upper : lower;
                if (cover <= 0.001F) continue;
                float soft = Math.min(1F, cover * 5F) * Math.min(1F, (0.62F - cover) * 6F + 0.4F);
                int depth = Math.round((cover + (shape * (side == 0 ? 1F : 0.8F) + 0.12F * (side == 0 ? ragged : -ragged)) * soft) * h / step) * step;
                if (depth <= 0) continue;
                int from = side == 0 ? 0 : h - depth, to = side == 0 ? depth : h, edge = side == 0 ? depth : from;
                graphics.fill(x, from, x + step, to, DARK);
                if (rim <= 0F || cover > 0.6F) continue;
                int inner = side == 0 ? -step : 0, outer = side == 0 ? 0 : -step;
                graphics.fill(x, edge + inner, x + step, edge + inner + step, ARGB.color(rim, ARGB.srgbLerp(0.35F, 0xFF000000 | colour, -1)));
                graphics.fill(x, edge + outer, x + step, edge + outer + step, ARGB.color(rim * 0.35F, colour));
            }
        }
    }

    /** A strand that whips across from one side and stays. since: ticks after it started. */
    private static void lace(GuiGraphicsExtractor graphics, int i, float since, int colour, boolean calm) {
        if (since <= 0F) return;
        int w = graphics.guiWidth(), h = graphics.guiHeight(), step = Math.max(3, h / 60);
        float reach = Ease.out(Math.min(1F, since / 1.7F)), hot = Math.max(calm ? 0.15F : 0.3F, 1F - since * 0.3F);
        boolean fromRight = i == 1;
        float y0 = new float[] {0.36F, 0.7F, 0.42F}[i], slope = new float[] {0.24F, 0.2F, -0.05F}[i], thick = new float[] {0.055F, 0.07F, 0.09F}[i];
        for (int x = 0; x < w * reach; x += step) {
            float s = (float) x / w, tip = Math.min(1F, (reach - s) * 6F);
            int middle = Math.round((y0 + slope * s + 0.03F * wave(s * 14F, i * 3) + 0.02F * wave(s * 37F, i) - 0.06F * Mth.sin(s * Mth.PI) * Math.max(0F, 1F - since * 0.4F)) * h / step) * step;
            int half = Math.max(step, Math.round(thick * (0.55F + 0.45F * tip + 0.5F * (s - 0.5F) * (s - 0.5F)) * tip * h / step) * step);
            int left = fromRight ? w - x - step : x;
            graphics.fill(left, middle - half - step, left + step, middle + half + step, ARGB.color(0.45F, DARK & 0xFFFFFF));
            graphics.fill(left, middle - half, left + step, middle + half, DARK);
            graphics.fill(left, middle - half, left + step, middle - half + step, 0xFF1E3F45);
            // The vein in it.
            int vein = middle + Math.round(0.4F * half * wave(s * 22F, i + 5) / step) * step;
            graphics.fill(left, vein, left + step, vein + step, ARGB.color(hot, colour));
        }
    }

    /** Rough and repeatable, -1..1. */
    private static float wave(float x, int seed) {
        return 0.6F * Mth.sin(x + seed * 1.7F) + 0.4F * Mth.sin(x * 2.3F + seed * 3.1F);
    }

    private SymbioteScreen() {}
}
