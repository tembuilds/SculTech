package dev.scultech.client.render.silt;

import dev.scultech.ModConfig;
import dev.scultech.SculTech;
import dev.scultech.client.ability.CutterDrawing;
import dev.scultech.client.render.rivet.Ease;
import dev.scultech.registry.ModAttachments;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.util.context.ContextKey;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ExtractLevelRenderStateEvent;
import net.neoforged.neoforge.client.event.SubmitCustomGeometryEvent;

/** Nanobots that a SILT has sent at somebody: out of its chest, through the air, and all over the target until their time is up. Only looks, the server decides whom they hurt. */
@EventBusSubscriber(modid = SculTech.MODID, value = Dist.CLIENT)
public final class Raids {
    private static final int COUNT = 72;
    /** Ticks in the air, as on the server; until the last one has set out; to fall off at the end. */
    private static final float FLIGHT = 10F, LEAVE = 9F, FALL = 14F;
    /** Blocks from one's own eyes in which nothing of it is drawn, or it would fill the view. */
    private static final float NEAR = 0.9F;

    private static final class Raid {
        final int player, target;
        final long start;
        /** Where they end up, with the size of the target. Kept for when that is gone. */
        Vec3 at;
        float wide = 0.6F, high = 1.8F;
        /** When it was over, or in the future. */
        long over;

        Raid(int player, int target, Vec3 at, long start) {
            this.player = player;
            this.target = target;
            this.at = at;
            this.start = start;
            over = start + (long) FLIGHT + 20L * ModConfig.SYNCED.swarmSeconds.get();
        }
    }

    /** Places in blocks from the camera. gone: ticks since it was over, less than 0 before. */
    private record Seen(Vec3 from, Vec3 feet, float wide, float high, float time, float gone, int glow, int light, int seed) {}

    private static final ContextKey<List<Seen>> KEY = new ContextKey<>(SculTech.id("raids"));
    private static final List<Raid> RAIDS = new ArrayList<>();

    private Raids() {}

    public static void send(Player player, int target, Vec3 at) {
        RAIDS.removeIf(raid -> raid.player == player.getId() && raid.target == target);
        RAIDS.add(new Raid(player.getId(), target, at, player.level().getGameTime()));
    }

    static void clear() {
        RAIDS.clear();
    }

    @SubscribeEvent
    static void extract(ExtractLevelRenderStateEvent event) {
        if (RAIDS.isEmpty()) return;
        ClientLevel level = event.getLevel();
        long now = level.getGameTime();
        float partial = event.getDeltaTracker().getGameTimeDeltaPartialTick(false);
        Vec3 eye = event.getCamera().position();
        RAIDS.removeIf(raid -> now < raid.start || now - raid.over > FALL);
        List<Seen> seen = new ArrayList<>();
        for (Raid raid : RAIDS) {
            Vec3 feet = raid.at.subtract(0, raid.high / 2, 0);
            if (level.getEntity(raid.target) instanceof LivingEntity target) {
                feet = target.getPosition(partial);
                raid.wide = target.getBbWidth();
                raid.high = target.getBbHeight();
                raid.at = feet.add(0, raid.high / 2, 0);
                if (!target.isAlive()) raid.over = Math.min(raid.over, now);
            } else raid.over = Math.min(raid.over, now);
            Vec3 from = raid.at;
            int glow = Grains.LIME;
            if (level.getEntity(raid.player) instanceof Player player) {
                from = player.getPosition(partial).add(0, player.getBbHeight() * 0.68, 0);
                glow = Grains.glow(ModAttachments.form(player).colours().glow());
            }
            seen.add(new Seen(from.subtract(eye), feet.subtract(eye), raid.wide, raid.high, now - raid.start + partial, now - raid.over + partial, glow,
                    LightCoordsUtil.getLightCoords(level, BlockPos.containing(raid.at)), raid.target));
        }
        event.getRenderState().setRenderData(KEY, seen);
    }

    @SubscribeEvent
    static void submit(SubmitCustomGeometryEvent event) {
        List<Seen> raids = event.getLevelRenderState().getRenderData(KEY);
        if (raids == null) return;
        for (Seen raid : raids) event.getSubmitNodeCollector().submitCustomGeometry(event.getPoseStack(), Grains.TYPE, (last, buffer) -> draw(new Grains.Pen(last, buffer, raid.light, false), raid));
    }

    private static void draw(Grains.Pen pen, Seen raid) {
        for (int i = 0; i < COUNT; i++) {
            int seed = raid.seed * 131 + i;
            float a = CutterDrawing.hash(seed, 71), b = CutterDrawing.hash(seed, 72), c = CutterDrawing.hash(seed, 73);
            float way = (raid.time - LEAVE * i / COUNT) / FLIGHT;
            if (way <= 0F) continue;
            // Crawling: each on its own height, now and then another one, round and round.
            float clock = raid.time * (0.05F + 0.07F * a), turn = b * Mth.TWO_PI + (c < 0.5F ? clock : -clock), height = 0.08F + 0.9F * (0.5F + 0.5F * Mth.sin(a * 40F + raid.time * 0.045F * (0.5F + c)));
            // On the box of the target, a little inside its corners.
            float cos = Mth.cos(turn), sin = Mth.sin(turn), square = raid.wide * 0.5F / Math.max(Math.max(Math.abs(cos), Math.abs(sin)), 0.8F) + 0.05F + 0.06F * c;
            double x = raid.feet.x + cos * square, y = raid.feet.y + raid.high * height, z = raid.feet.z + sin * square;
            float size = 1.5F + 0.9F * b;
            if (way < 1F) {
                float t = way * way * (3F - 2F * way) * 0.6F + way * 0.4F, arc = Mth.sin(t * Mth.PI), swirl = b * Mth.TWO_PI + t * 5F, off = arc * (0.25F + 0.45F * a);
                x = Mth.lerp(t, raid.from.x, x) + Mth.cos(swirl) * off;
                y = Mth.lerp(t, raid.from.y, y) + arc * 0.5F + Mth.sin(swirl) * off * 0.7F;
                z = Mth.lerp(t, raid.from.z, z) + Mth.sin(swirl) * off;
                size *= 0.6F + 0.4F * t;
            }
            float gone = Math.clamp((raid.gone - 5F * c) / (FALL - 5F), 0F, 1F);
            if (gone >= 1F) continue;
            if (gone > 0F) { // spent: they drop off and are nothing any more
                y -= gone * gone * 1.4F;
                size *= 1F - Ease.smooth(gone);
            }
            float away = (float) Math.sqrt(x * x + y * y + z * z);
            if (away < NEAR) continue;
            size *= Math.min(1F, 0.25F + away * 0.22F); // small before one's own eyes
            boolean awake = c < 0.24F && gone <= 0F;
            pen.grain((float) x * 16F, (float) y * 16F, (float) z * 16F, size, awake ? raid.glow : Grains.slate(a), awake, seed);
        }
    }
}
