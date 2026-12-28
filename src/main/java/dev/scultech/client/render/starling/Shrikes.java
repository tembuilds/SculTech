package dev.scultech.client.render.starling;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.scultech.SculTech;
import dev.scultech.client.render.FormRenderers;
import dev.scultech.client.render.rivet.RivetMotion.Placement;
import dev.scultech.form.SuitModule;
import dev.scultech.form.SuitPaint;
import dev.scultech.registry.ModAttachments;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.util.context.ContextKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ExtractLevelRenderStateEvent;
import net.neoforged.neoforge.client.event.SubmitCustomGeometryEvent;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;

/** The two Strike Fins: on the back of who has the module, and in the air for a moment when the server says that they struck. */
@EventBusSubscriber(modid = SculTech.MODID, value = Dist.CLIENT)
public final class Shrikes {
    /** Ticks: there, and there and back. */
    private static final float HIT = 2F, FLIGHT = 9F;
    private static final int TAIL = 6;
    /** Blocks from one's own eyes in which nothing of it is drawn: once a second it would fill the view. */
    private static final float NEAR = 1.8F;

    private record Strike(int target, Vec3 at, long start) {}

    /** @param body model space of the wearer's body and @param to the target, both in blocks from the camera */
    private record Flight(int player, Matrix4f body, Vector3f to, float time, SuitPaint paint, int light, float age, boolean own) {}

    private static final ContextKey<List<Flight>> KEY = new ContextKey<>(SculTech.id("shrikes"));
    /** On the body this frame: false while they are out. Nothing without the module. */
    private static final ContextKey<Boolean> HOME = new ContextKey<>(SculTech.id("shrikes_home"));
    private static final Map<Integer, Strike> STRIKES = new HashMap<>();
    /** Where the bodies came out this frame. Written by the player layer, read right after. */
    private static final Map<Integer, Matrix4f> BODIES = new HashMap<>();

    public static void strike(Player player, int target, Vec3 at) {
        STRIKES.put(player.getId(), new Strike(target, at, player.level().getGameTime()));
    }

    public static void clear() {
        STRIKES.clear();
    }

    public static void extract(Player player, AvatarRenderState state) {
        if (ModAttachments.form(player).modules().contains(SuitModule.SHRIKE_FINS)) state.setRenderData(HOME, !STRIKES.containsKey(player.getId()));
    }

    /** @param back where the plate of the back sits, or null while it is not there */
    static void submitBody(PoseStack pose, SubmitNodeCollector collector, AvatarRenderState state, @Nullable Placement back, StarlingPlates plates, SuitPaint paint, int light, int overlay) {
        Boolean home = state.getRenderData(HOME);
        if (home == null || back == null) return;
        if (!home) BODIES.put(state.id, new Matrix4f(pose.last().pose()).mul(Flock.blocks(back.matrix())));
        else if (!state.isInvisible) for (int side = -1; side <= 1; side += 2) plates.fin(pose, collector, new Placement(new Matrix4f(back.matrix()).mul(docked(side)), back.locked(), back.flash(), back.power()), paint, light, overlay, state.outlineColor);
    }

    /** Beside the pods, the tip up and outwards. Pixels in the space of the body. */
    private static Matrix4f docked(int side) {
        return new Matrix4f().translation(side * 5.2F, 1.5F, 5.5F).rotateZYX(side * 0.5F, 0F, -0.4F);
    }

    @SubscribeEvent
    static void extract(ExtractLevelRenderStateEvent event) {
        BODIES.clear();
        if (STRIKES.isEmpty()) return;
        ClientLevel level = event.getLevel();
        float partial = event.getDeltaTracker().getGameTimeDeltaPartialTick(false);
        Vec3 eye = event.getCamera().position();
        STRIKES.values().removeIf(strike -> level.getGameTime() - strike.start >= FLIGHT || level.getGameTime() < strike.start);
        List<Flight> flights = new ArrayList<>();
        STRIKES.forEach((id, strike) -> {
            if (!(level.getEntity(id) instanceof Player player)) return;
            Entity target = level.getEntity(strike.target);
            Vec3 to = target == null ? strike.at : target.getPosition(partial).add(0, target.getBbHeight() / 2, 0);
            flights.add(new Flight(id, Flock.model(player.getPosition(partial).subtract(eye), Mth.rotLerp(partial, player.yBodyRotO, player.yBodyRot), player.getScale()), to.subtract(eye).toVector3f(),
                    level.getGameTime() - strike.start + partial, ModAttachments.form(player).colours(), LightCoordsUtil.getLightCoords(level, BlockPos.containing(player.getEyePosition(partial))), player.tickCount + partial,
                    player == event.getCamera().entity() && !event.getCamera().isDetached()));
        });
        event.getRenderState().setRenderData(KEY, flights);
    }

    @SubscribeEvent
    static void submit(SubmitCustomGeometryEvent event) {
        List<Flight> flights = event.getLevelRenderState().getRenderData(KEY);
        StarlingPlates plates = FormRenderers.STARLING.plates();
        if (flights == null || plates == null) return;
        for (Flight flight : flights) {
            Flames flames = new Flames();
            for (int side = -1; side <= 1; side += 2) fin(event.getPoseStack(), event.getSubmitNodeCollector(), plates, flames, flight, side);
            flames.submit(event.getPoseStack(), event.getSubmitNodeCollector(), flight.paint.glow());
        }
    }

    private static void fin(PoseStack pose, SubmitNodeCollector collector, StarlingPlates plates, Flames flames, Flight flight, int side) {
        Matrix4f dock = new Matrix4f(BODIES.getOrDefault(flight.player, flight.body)).mul(Flock.blocks(docked(side)));
        Vector3f from = dock.getTranslation(new Vector3f()), at = place(from, flight.to, side, flight.time), way = place(from, flight.to, side, flight.time + 0.1F).sub(place(from, flight.to, side, flight.time - 0.1F));
        if (way.lengthSquared() < 1.0E-6F) way.set(0F, 1F, 0F);
        way.normalize();
        // It turns out of its place and back into it.
        float loose = Math.clamp(Math.min(flight.time / 0.6F, (FLIGHT - flight.time) / 2.5F), 0F, 1F);
        Quaternionf turn = dock.getNormalizedRotation(new Quaternionf()).slerp(new Quaternionf().rotationTo(new Vector3f(0F, -1F, 0F), way), loose);
        boolean seen = !flight.own || at.length() > NEAR;
        if (seen) plates.fin(pose, collector, new Placement(new Matrix4f().translation(at.x * 16F, at.y * 16F, at.z * 16F).rotate(turn).scale(dock.getScale(new Vector3f())), true, 0F, 1F), flight.paint, flight.light, OverlayTexture.NO_OVERLAY, 0);
        Vector3f back = turn.transform(new Vector3f(0F, 1F, 0F));
        if (seen) flames.jet(new Vector3f(back).mul(0.3F).add(at), back, 7F * loose, 1F, Flames.PIXEL, side + 7, flight.age);
        Vector3f last = at;
        for (int i = 1; i <= TAIL && flight.time - i * 0.35F > 0F; i++) {
            Vector3f next = place(from, flight.to, side, flight.time - i * 0.35F);
            if (!flight.own || Math.min(last.length(), next.length()) > NEAR) flames.beam(last.x, last.y, last.z, next.x, next.y, next.z, Flames.PIXEL * (0.8F - 0.1F * i), i < 3 ? Flames.TORN : Flames.DIM, i * 5 + side);
            last = next;
        }
    }

    /** Almost straight there, and back in a wide bow, each on its own side. */
    private static Vector3f place(Vector3f from, Vector3f to, int side, float time) {
        float t = Math.clamp(time, 0F, FLIGHT), there = t < HIT ? t / HIT : 1F - Mth.smoothstep((t - HIT) / (FLIGHT - HIT));
        Vector3f way = new Vector3f(to).sub(from), out = new Vector3f(way).cross(0F, 1F, 0F);
        if (out.lengthSquared() < 1.0E-4F) out.set(1F, 0F, 0F);
        float bow = Mth.sin(there * Mth.PI) * (t < HIT ? 0.3F : 0.8F + 0.12F * way.length());
        return new Vector3f(way).mul(there).add(from).add(out.normalize(side * bow)).add(0F, t < HIT ? 0F : bow * 0.6F, 0F);
    }

    private Shrikes() {}
}
