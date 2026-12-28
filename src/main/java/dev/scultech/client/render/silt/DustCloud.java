package dev.scultech.client.render.silt;

import dev.scultech.SculTech;
import dev.scultech.client.ability.AbilityEffects;
import dev.scultech.client.ability.CutterDrawing;
import dev.scultech.registry.ModAttachments;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.util.context.ContextKey;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ExtractLevelRenderStateEvent;
import net.neoforged.neoforge.client.event.RenderPlayerEvent;
import net.neoforged.neoforge.client.event.SubmitCustomGeometryEvent;

/** A SILT in Dust Form: its nanobots leave the shape of the body, swirl along with it, and find together again. */
@EventBusSubscriber(modid = SculTech.MODID, value = Dist.CLIENT)
public final class DustCloud {
    private static final int COUNT = 220;
    /** Ticks to come apart, and to find together before the end. */
    private static final float APART = 5F;
    /** Blocks from one's own eyes in which nothing of it is drawn. */
    private static final float NEAR = 0.8F;

    /** Feet in blocks from the camera. spread: 0 = a body .. 1 = a cloud. */
    private record Seen(Vec3 feet, Vec3 speed, float spread, float time, int glow, int light, int seed) {}

    private static final ContextKey<List<Seen>> KEY = new ContextKey<>(SculTech.id("dust_clouds"));

    private DustCloud() {}

    /** They themselves are not there meanwhile. Their Mirror is, and it has another id. */
    @SubscribeEvent
    static void hide(RenderPlayerEvent.Pre<?> event) {
        if (AbilityEffects.dustLeft(event.getRenderState().id, event.getPartialTick()) > 0F) event.setCanceled(true);
    }

    @SubscribeEvent
    static void extract(ExtractLevelRenderStateEvent event) {
        ClientLevel level = event.getLevel();
        float partial = event.getDeltaTracker().getGameTimeDeltaPartialTick(false);
        Vec3 eye = event.getCamera().position();
        List<Seen> seen = new ArrayList<>();
        for (Player player : level.players()) {
            float left = AbilityEffects.dustLeft(player.getId(), partial);
            if (left <= 0F) continue;
            float since = AbilityEffects.dustSince(player.getId(), partial);
            Vec3 feet = player.getPosition(partial);
            seen.add(new Seen(feet.subtract(eye), player.position().subtract(new Vec3(player.xo, player.yo, player.zo)), Mth.smoothstep(Math.clamp(Math.min(since, left) / APART, 0F, 1F)), since,
                    Grains.glow(ModAttachments.form(player).colours().glow()), LightCoordsUtil.getLightCoords(level, BlockPos.containing(feet.add(0, 1, 0))), player.getId()));
        }
        event.getRenderState().setRenderData(KEY, seen);
    }

    @SubscribeEvent
    static void submit(SubmitCustomGeometryEvent event) {
        List<Seen> clouds = event.getLevelRenderState().getRenderData(KEY);
        if (clouds == null) return;
        for (Seen cloud : clouds) event.getSubmitNodeCollector().submitCustomGeometry(event.getPoseStack(), Grains.TYPE, (last, buffer) -> draw(new Grains.Pen(last, buffer, cloud.light, false), cloud));
    }

    private static void draw(Grains.Pen pen, Seen cloud) {
        for (int i = 0; i < COUNT; i++) {
            int seed = cloud.seed * 131 + i;
            float a = CutterDrawing.hash(seed, 81), b = CutterDrawing.hash(seed, 82), c = CutterDrawing.hash(seed, 83);
            float turn = b * Mth.TWO_PI + cloud.time * (0.1F + 0.25F * a) * cloud.spread, radius = Mth.lerp(cloud.spread, 0.28F, 0.25F + 0.75F * c);
            float height = 0.05F + 1.75F * a + 0.25F * cloud.spread * Mth.sin(cloud.time * 0.3F + b * 20F), behind = (6F * c - 2.5F) * cloud.spread; // the last ones trail, the first fly ahead where their own eyes see them
            float x = (float) (cloud.feet.x - cloud.speed.x * behind) + Mth.cos(turn) * radius, y = (float) (cloud.feet.y - cloud.speed.y * behind) + height, z = (float) (cloud.feet.z - cloud.speed.z * behind) + Mth.sin(turn) * radius;
            float away = Mth.sqrt(x * x + y * y + z * z);
            if (away < NEAR) continue;
            boolean awake = b < 0.22F;
            pen.grain(x * 16F, y * 16F, z * 16F, (Mth.lerp(cloud.spread, 2.6F, 1.5F) + 0.8F * a) * Math.min(1F, 0.25F + away * 0.22F), awake ? cloud.glow : Grains.slate(a), awake, seed);
        }
    }
}
