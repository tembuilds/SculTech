package dev.scultech.client.ability;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.scultech.SculTech;
import dev.scultech.client.render.symbiote.Limbs;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Camera;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.core.BlockPos;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.context.ContextKey;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ExtractLevelRenderStateEvent;
import net.neoforged.neoforge.client.event.SubmitCustomGeometryEvent;
import org.joml.Vector3f;

/** The tentacles of a Grappler as they see them themselves: only those that do something, from the edges of the view, never close to the eyes. */
@EventBusSubscriber(modid = SculTech.MODID, value = Dist.CLIENT)
final class LimbDrawing {
    private record Limb(Vector3f[] line, float open, int colour, int lightA, int lightB) {}

    private static final ContextKey<List<Limb>> KEY = new ContextKey<>(SculTech.id("limbs"));
    /** Blocks around the eyes that stay free. */
    private static final double FREE = 1.5;
    private static final float THICK = 0.085F;

    @SubscribeEvent
    static void extract(ExtractLevelRenderStateEvent event) {
        Camera view = event.getCamera();
        if (!(view.entity() instanceof Player self) || view.isDetached()) return;
        Vec3 eye = view.position(), right = new Vec3(view.leftVector()).scale(-1), up = new Vec3(view.upVector()), ahead = new Vec3(view.forwardVector());
        List<Limbs.Seen> seen = Limbs.seen(self, eye, right, up, ahead, event.getDeltaTracker().getGameTimeDeltaPartialTick(false));
        if (seen.isEmpty()) return;
        List<Limb> limbs = new ArrayList<>();
        for (Limbs.Seen one : seen) {
            Vector3f[] line = new Vector3f[one.line().length];
            for (int i = 0; i < line.length; i++) {
                Vec3 at = one.line()[i].subtract(eye);
                double far = at.length();
                line[i] = (far < FREE && far > 1.0E-3 ? at.scale(FREE / far) : at).toVector3f();
            }
            int a = LightCoordsUtil.getLightCoords(event.getLevel(), BlockPos.containing(eye)), b = LightCoordsUtil.getLightCoords(event.getLevel(), BlockPos.containing(one.line()[line.length - 1]));
            limbs.add(new Limb(line, one.open(), AbilityEffects.colour(self), a, b));
        }
        event.getRenderState().setRenderData(KEY, limbs);
    }

    @SubscribeEvent
    static void submit(SubmitCustomGeometryEvent event) {
        List<Limb> limbs = event.getLevelRenderState().getRenderData(KEY);
        if (limbs == null) return;
        SubmitNodeCollector collector = event.getSubmitNodeCollector();
        PoseStack pose = event.getPoseStack(); // the camera is its origin
        for (Limb limb : limbs) {
            AbilityDrawing.flesh(collector, pose, limb.line, s -> THICK * (1F - 0.6F * s), limb.colour, limb.lightA, limb.lightB);
            if (limb.open >= 0F) for (Vector3f[] finger : Limbs.fingers(limb.line, limb.open, THICK)) {
                collector.submitCustomGeometry(pose, AbilityDrawing.BONE, (last, buffer) -> Strokes.flesh(last, buffer, finger, s -> THICK * (0.42F - 0.34F * s), 0.8F, -1, limb.lightB, limb.lightB));
            }
        }
    }

    private LimbDrawing() {}
}
