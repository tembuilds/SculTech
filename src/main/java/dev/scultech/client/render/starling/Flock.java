package dev.scultech.client.render.starling;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.scultech.SculTech;
import dev.scultech.client.render.FirstPersonForms;
import dev.scultech.client.render.FormRenderers;
import dev.scultech.client.render.rivet.GantrySpace;
import dev.scultech.client.render.rivet.RivetMotion;
import dev.scultech.client.render.rivet.RivetPose;
import dev.scultech.client.render.rivet.RivetRenderer;
import dev.scultech.client.render.rivet.RivetShape.Limb;
import dev.scultech.client.render.silt.Grains;
import dev.scultech.client.render.silt.SiltTrail;
import dev.scultech.client.render.starling.StarlingShape.Piece;
import dev.scultech.form.FormState;
import dev.scultech.form.FormType;
import dev.scultech.form.Scene;
import dev.scultech.gantry.GantryPadBlockEntity;
import dev.scultech.form.SuitPaint;
import dev.scultech.registry.ModAttachments;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.util.context.ContextKey;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ExtractLevelRenderStateEvent;
import net.neoforged.neoforge.client.event.SubmitCustomGeometryEvent;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;

/**
 * The parts of a Starling while they are in the air, and the trail of a boost. Drawn in the world and not on the player, so the wearer sees them in first
 * person, and they are there when the wearer is out of view. A part that is on its limb belongs to {@link StarlingRenderer}.
 */
@EventBusSubscriber(modid = SculTech.MODID, value = Dist.CLIENT)
public final class Flock {
    /**
     * @param body  the player's model space, blocks from the camera; @param hand the own arm in first person, or null
     * @param home  model space of the pad if the parts hang there, or null; @param far else where they come from, from the camera
     */
    private record Coming(int player, Scene scene, float frame, Matrix4f body, @Nullable Matrix4f hand, Limb handLimb, @Nullable Matrix4f home, Vector3f far, SuitPaint paint, int light, float age, boolean own) {}

    /** x y z of each point from the camera, newest first; a NaN ends a piece. */
    private record Trail(int player, float[] points, Vector3f side, int tint, float age, boolean silt, int light, boolean rightOnly) {}

    private record Drawn(List<Coming> coming, List<Trail> trails) {}

    private static final ContextKey<Drawn> KEY = new ContextKey<>(SculTech.id("starling_flock"));
    /** Where the limbs of the players came out this frame. Written by the player layer, read right after. */
    private static final Map<Integer, Matrix4f[]> LIMBS = new HashMap<>();
    /** The same for the nozzles under the feet of whoever boosts, left and right. */
    private static final Map<Integer, Vector3f[]> FEET = new HashMap<>();
    private static final int TRAIL = 27, TAIL = 12;

    private Flock() {}

    static void limbsAt(int player, Matrix4f[] limbs) {
        LIMBS.put(player, limbs);
    }

    public static void footAt(int player, boolean right, Vector3f at) {
        FEET.computeIfAbsent(player, id -> new Vector3f[2])[right ? 1 : 0] = at;
    }

    @SubscribeEvent
    static void extract(ExtractLevelRenderStateEvent event) {
        LIMBS.clear();
        FEET.clear();
        ClientLevel level = event.getLevel();
        Camera camera = event.getCamera();
        Drawn drawn = null;
        for (Player player : level.players()) {
            FormState form = ModAttachments.form(player);
            Scene scene = form.scene().orElse(null);
            boolean coming = scene != null && scene.type().suit() == FormType.STARLING && !player.isSpectator();
            Flying flying = Flying.of(player);
            if (!coming && (flying == null || !flying.trail)) continue;
            if (drawn == null) drawn = new Drawn(new ArrayList<>(), new ArrayList<>());
            float partial = event.getDeltaTracker().getGameTimeDeltaPartialTick(false);
            if (coming) drawn.coming.add(coming(level, camera, player, form, scene, partial));
            else trail(drawn, camera, player, flying, form, partial);
        }
        event.getRenderState().setRenderData(KEY, drawn);
    }

    private static Coming coming(ClientLevel level, Camera camera, Player player, FormState form, Scene scene, float partial) {
        Vec3 eye = camera.position(), feet = player.getPosition(partial);
        Matrix4f body = model(feet.subtract(eye), Mth.rotLerp(partial, player.yBodyRotO, player.yBodyRot), player.getScale());
        boolean own = player == camera.entity() && !camera.isDetached(), right = player.getMainArm() == HumanoidArm.RIGHT;
        Matrix4f home = null;
        // Not if another suit hangs on the hooks.
        if (level.getBlockEntity(BlockPos.containing(scene.anchor())) instanceof GantryPadBlockEntity pad && !pad.view().suit()) home = model(pad.anchor().subtract(eye), pad.yaw(), 1F);
        return new Coming(player.getId(), scene, scene.frame(level.getGameTime(), partial), body, own && player.getMainHandItem().isEmpty() ? hand(camera, right) : null,
                right ? Limb.RIGHT_ARM : Limb.LEFT_ARM, home, scene.anchor().subtract(eye).toVector3f(), form.colours(),
                LightCoordsUtil.getLightCoords(level, BlockPos.containing(player.getEyePosition(partial))), player.tickCount + partial, own);
    }

    static Matrix4f model(Vec3 at, float yaw, float scale) {
        return new Matrix4f().translation(at.toVector3f()).scale(scale).mul(GantrySpace.model(yaw));
    }

    /** The space of the bare arm that the game draws in first person, moved into the world: that hand is always seen with a view of 70 degrees. */
    private static Matrix4f hand(Camera camera, boolean right) {
        PoseStack pose = new PoseStack();
        FirstPersonForms.placeEmptyHand(pose, right ? HumanoidArm.RIGHT : HumanoidArm.LEFT, 0F);
        float zoom = (float) (Math.tan(Math.toRadians(camera.getFov() / 2)) / Math.tan(Math.toRadians(35))), side = right ? 1F : -1F;
        return new Matrix4f().rotation(camera.rotation()).scale(zoom, zoom, 1F).mul(pose.last().pose()).translate(side * -5F / 16F, 2F / 16F, 0F).rotateZ(side * 0.1F);
    }

    @SubscribeEvent
    static void submit(SubmitCustomGeometryEvent event) {
        Drawn drawn = event.getLevelRenderState().getRenderData(KEY);
        if (drawn == null) return;
        SubmitNodeCollector collector = event.getSubmitNodeCollector();
        for (Coming coming : drawn.coming) submit(event.getPoseStack(), collector, coming);
        for (Trail trail : drawn.trails) submit(event.getPoseStack(), collector, trail);
    }

    // ---- the parts ----

    private static void submit(PoseStack pose, SubmitNodeCollector collector, Coming coming) {
        StarlingPlates plates = FormRenderers.STARLING.plates();
        if (plates == null) return;
        Scene scene = coming.scene;
        boolean near = coming.home != null;
        float way = scene.rate() < 0F ? -1F : 1F;
        Matrix4f[] seen = LIMBS.get(coming.player);
        Flames flames = new Flames();
        Vector3f at = new Vector3f(), before = new Vector3f(), after = new Vector3f();
        for (Piece piece : Piece.ALL) {
            if (scene.type().protects(piece.part, coming.frame)) continue;
            float along = Route.along(scene.type(), piece, coming.frame, near);
            if (along < 0F || coming.own && piece == Piece.HELMET && along > 0.8F) continue; // or it is all one sees; the rest is StarlingVisor
            Matrix4f limb = coming.hand != null && piece.limb == coming.handLimb ? coming.hand : seen != null ? seen[piece.limb.ordinal()] : standing(coming, piece.limb);
            Matrix4f home = near ? new Matrix4f(coming.home).mul(blocks(RivetMotion.docked(piece).matrix())) : null;
            Route route = new Route(piece, home, coming.far, limb, scene.seed());
            float hot = scene.type().kind == dev.scultech.form.SceneType.Kind.OFF ? 0.8F * (1F - Math.min(1F, (coming.frame - scene.type().lock(piece.part)) / 4F)) : 0F;
            plates.submit(pose, collector, piece, new RivetMotion.Placement(route.matrix(along), false, hot, along > 0F ? 0.5F : 0F), coming.paint, coming.light, OverlayTexture.NO_OVERLAY, 0);
            if (along > 0F) flame(flames, route, scene, piece, coming, near, way, along, at, before, after);
        }
        flames.submit(pose, collector, coming.paint.glow());
    }

    /** Against the way it moves, and behind it a trail of where it has been. */
    private static void flame(Flames flames, Route route, Scene scene, Piece piece, Coming coming, boolean near, float way, float along, Vector3f at, Vector3f before, Vector3f after) {
        route.place(along, at);
        route.place(clamped(scene, piece, coming.frame - 0.25F * way, near), before);
        route.place(clamped(scene, piece, coming.frame + 0.25F * way, near), after);
        Vector3f back = before.sub(after);
        float speed = back.length() * 2F; // blocks per tick
        if (speed < 0.03F) back.set(0F, -1F, 0F);
        else back.normalize();
        // Far away a pixel would not be seen.
        float unit = Flames.PIXEL * (1F + at.length() / 14F), length = Math.min(14F, 3F + speed * 9F) * (along > Route.CURVE ? 0.6F : 1F);
        Vector3f from = new Vector3f(back).mul(0.2F).add(at);
        flames.jet(from, back, length, 1.1F, unit, piece.ordinal() * 13, coming.age);
        if (along >= Route.CURVE && speed < 0.05F) return;
        Vector3f last = from, next = new Vector3f();
        for (int i = 1; i <= TAIL; i++) {
            float then = Route.along(scene.type(), piece, coming.frame - i * 0.5F * way, near);
            if (then <= 0F || scene.type().protects(piece.part, coming.frame - i * 0.5F * way)) break;
            route.place(then, next);
            // It breaks up into dashes and pixels.
            float left = i < 4 ? 1F : 0.8F - 0.05F * i, wide = Flames.PIXEL * (1F + next.length() / 14F) * (0.85F - 0.055F * i);
            flames.beam(last.x, last.y, last.z, Mth.lerp(left, last.x, next.x), Mth.lerp(left, last.y, next.y), Mth.lerp(left, last.z, next.z), wide, i % 3 == 0 ? Flames.BRIGHT : i < 6 ? Flames.TORN : Flames.DIM, i * 5);
            last = new Vector3f(next);
        }
    }

    private static float clamped(Scene scene, Piece piece, float frame, boolean near) {
        return scene.type().protects(piece.part, frame) ? 1F : Math.max(0F, Route.along(scene.type(), piece, frame, near));
    }

    /** For someone who is not drawn, like oneself in first person: arms a little away from the body, as {@link StarlingRenderer#pose} holds them. */
    private static Matrix4f standing(Coming coming, Limb limb) {
        float open = limb == Limb.RIGHT_ARM || limb == Limb.LEFT_ARM ? RivetPose.weight(coming.frame, coming.scene.type().length) * StarlingRenderer.OPEN : 0F;
        return new Matrix4f(coming.body).translate(limb.x / 16F, limb.y / 16F, limb.z / 16F).rotateZ(limb.x < 0 ? open : -open);
    }

    static Matrix4f blocks(Matrix4f pixels) {
        return new Matrix4f(pixels).setTranslation(pixels.m30() / 16F, pixels.m31() / 16F, pixels.m32() / 16F);
    }

    // ---- the trail ----

    private static void trail(Drawn drawn, Camera camera, Player player, Flying flying, FormState form, float partial) {
        float[] points = new float[TRAIL * 3];
        double[] at = new double[3];
        Vec3 eye = camera.position();
        for (int i = 0; i < TRAIL; i++) {
            // It begins behind the feet, which are most of a block behind the middle of the body.
            boolean there = flying.ago(0.75 + i * 0.25, partial, at);
            points[i * 3] = there ? (float) (at[0] - eye.x) : Float.NaN;
            points[i * 3 + 1] = (float) (at[1] + 0.95 * player.getScale() - eye.y);
            points[i * 3 + 2] = (float) (at[2] - eye.z);
        }
        Vector3f side = flying.way().toVector3f().cross(0F, 1F, 0F);
        if (side.lengthSquared() < 0.001F) side.set(1F, 0F, 0F);
        drawn.trails.add(new Trail(player.getId(), points, side.normalize(0.13F), form.wears(FormType.SCULTECH) && form.colours().glow() == 0 ? dev.scultech.silt.SculTechItem.AMBER : form.colours().glow(), player.tickCount + partial, form.wears(FormType.SILT),
                LightCoordsUtil.getLightCoords(player.level(), BlockPos.containing(player.getEyePosition(partial))), form.wears(FormType.SCULTECH)));
    }

    private static void submit(PoseStack pose, SubmitNodeCollector collector, Trail trail) {
        if (trail.silt) {
            collector.submitCustomGeometry(pose, Grains.TYPE, (last, buffer) -> SiltTrail.draw(new Grains.Pen(last, buffer, trail.light, false), trail.points, trail.side, trail.age, Grains.glow(trail.tint), trail.player * 31));
            return;
        }
        Flames flames = new Flames();
        Vector3f[] feet = FEET.get(trail.player);
        for (int s = trail.rightOnly ? 1 : -1; s <= 1; s += 2) { // the other foot of a SculTech suit is sculk
            List<Vector3f> way = new ArrayList<>();
            Vector3f foot = feet == null ? null : feet[s < 0 ? 0 : 1];
            for (int i = 0; i < TRAIL; i++) {
                float x = trail.points[i * 3];
                if (Float.isNaN(x)) { // switched off or on again: what is behind the gap burns on by itself
                    flames.trail(way, trail.player * 31 + s, trail.age, i - way.size());
                    way.clear();
                    continue;
                }
                float spread = s * (1F + i * 0.036F); // they drift apart
                Vector3f at = new Vector3f(x + trail.side.x * spread, trail.points[i * 3 + 1], trail.points[i * 3 + 2] + trail.side.z * spread);
                if (i == 0 && foot != null && foot.distanceSquared(at) < 9F) way.add(foot);
                way.add(at);
            }
            flames.trail(way, trail.player * 31 + s, trail.age, TRAIL - way.size());
        }
        flames.submit(pose, collector, trail.tint);
    }
}
