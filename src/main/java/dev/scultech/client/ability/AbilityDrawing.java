package dev.scultech.client.ability;

import dev.scultech.form.SuitPaint;
import dev.scultech.client.render.silt.DustStream;
import dev.scultech.ability.Cutter;
import dev.scultech.ability.Fusion;
import dev.scultech.ability.Sculk;
import static dev.scultech.ability.Abilities.*;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.scultech.ModConfig;
import dev.scultech.SculTech;
import dev.scultech.ability.Aim;
import dev.scultech.client.render.FirstPersonForms;
import dev.scultech.form.FormType;
import dev.scultech.registry.ModAttachments;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.core.BlockPos;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.util.context.ContextKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ExtractLevelRenderStateEvent;
import net.neoforged.neoforge.client.event.SubmitCustomGeometryEvent;
import org.jspecify.annotations.Nullable;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * Beams ({@link RepulsorDrawing}), whips and tendrils, drawn in the world so that they are right in first person and for everybody else.
 * "extract" reads the world, "submit" only what was extracted, plus where the hands of the players came out this frame ({@link AbilityPoses}).
 */
@EventBusSubscriber(modid = SculTech.MODID, value = Dist.CLIENT)
final class AbilityDrawing {
    private record Whip(int id, Vec3 hand, float age, float yaw, float pitch, float range, int colour, int light) {}
    /** out: 0..1 of the way there, wobble: waves along it, sag: blocks. wrap: half width and height of the creature it holds, or null. */
    private record Cord(int id, Vec3 hand, Vec3 grip, float out, float wobble, float sag, float age, boolean holds, @Nullable Vec3 face,
                        @Nullable Vec3 wrap, int colour, int lightA, int lightB) {}
    private record Ring(Vec3 centre, float radius, float alpha, int colour) {}
    private record Howl(Vec3 from, Vec3 to, HowlDrawing.Howl look) {}
    private record Drawn(List<CutterDrawing.Laser> lasers, List<DustStream.Stream> streams, List<Howl> howls, List<RepulsorDrawing.Beam> beams, List<RepulsorDrawing.Orb> orbs, List<Whip> whips, List<Cord> cords, List<Ring> rings, Vec3 camera) {}

    private static final ContextKey<Drawn> KEY = new ContextKey<>(SculTech.id("abilities"));
    private static final RenderType FLESH = RenderTypes.entityCutout(SculTech.id("textures/entity/ability/tentacle.png"));
    private static final RenderType VEINS = RenderTypes.eyes(SculTech.id("textures/entity/ability/tentacle_glow.png"));
    static final RenderType BONE = RenderTypes.entityCutout(SculTech.id("textures/entity/ability/claw.png"));

    static final float WHIP_LIFE = 9F;
    static final int BOOM_LIFE = 20;
    /** Added to the id of a player: the light in their chest is in no hand. */
    private static final int SEAM = 1 << 30;

    /** Hands of the players drawn in this frame, in the world. Written by the player layer, read right after. */
    private static final Map<Integer, Vec3> HANDS = new HashMap<>();
    static Vec3 camera = Vec3.ZERO;
    /** In your own eyes: the hand that is always seen, and the sculk hand of a SculTech suit. */
    private static @Nullable Vec3 firstPerson, firstPersonSculk;

    /** What HANDS calls a hand: that of a player, or the sculk hand of a SculTech suit. */
    static int key(int player, boolean sculk) {
        return sculk ? ~player : player;
    }

    /** A SculTech suit: metal on the right, sculk on the left, for left-handed people too. */
    static HumanoidArm arm(Player player, boolean sculk) {
        return Sculk.worn(player) ? sculk ? HumanoidArm.LEFT : HumanoidArm.RIGHT : player.getMainArm();
    }

    static void handAt(int player, Vec3 fromCamera) {
        HANDS.put(player, camera.add(fromCamera));
    }

    /** Roughly where the main hand is, for particles and for players that were not drawn. */
    static Vec3 hand(Player player, boolean sculk) {
        Vec3 own = sculk ? firstPersonSculk : firstPerson;
        if (player == Minecraft.getInstance().player && Minecraft.getInstance().options.getCameraType().isFirstPerson() && own != null) return own;
        Vec3 seen = HANDS.get(key(player.getId(), sculk));
        return seen != null && seen.distanceToSqr(player.position()) < 16 ? seen : guess(player, 1F, sculk);
    }

    private static Vec3 guess(Player player, float partial, boolean sculk) {
        float yaw = Mth.rotLerp(partial, player.yBodyRotO, player.yBodyRot);
        Vec3 right = Aim.look(yaw + (arm(player, sculk) == HumanoidArm.RIGHT ? 90F : -90F), 0F);
        return player.getPosition(partial).add(0, player.getBbHeight() * 0.72, 0).add(right.scale(0.3)).add(player.getViewVector(partial).scale(0.55));
    }

    /** The fist of vanilla's first person arm, moved to where the world must have it to be seen in the same place: the hand is always drawn with a view of 70 degrees. */
    private static Vec3 firstPersonHand(Player player, Camera camera, float now, boolean sculk) {
        HumanoidArm side = arm(player, sculk);
        float invert = side == HumanoidArm.RIGHT ? 1F : -1F;
        PoseStack pose = new PoseStack();
        Acting acting = AbilityEffects.ACTING.get(player.getId());
        if (acting != null) AbilityPoses.move(pose, acting, now, invert, !Sculk.worn(player) || !sculk, !Sculk.worn(player) || sculk);
        FirstPersonForms.placeEmptyHand(pose, side, 0F);
        Matrix4f arm = new Matrix4f(pose.last().pose()).translate(invert * -5F / 16F, 2F / 16F, 0F).rotateZ(invert * 0.1F);
        // The lance starts just in front of the gauntlet, everything that grows starts inside the hand.
        boolean lance = !sculk && acting != null && (acting.lance >= 0 || acting.cut >= 0 || now - acting.fired < 12F);
        Vector3f fist = arm.transformPosition(new Vector3f(invert * -1F / 16F, (lance ? 13F : 8F) / 16F, 0F));
        double zoom = Math.tan(Math.toRadians(camera.getFov() / 2)) / Math.tan(Math.toRadians(35));
        return camera.position().add(new Vec3(camera.leftVector()).scale(-fist.x * zoom)).add(new Vec3(camera.upVector()).scale(fist.y * zoom))
                .add(new Vec3(camera.forwardVector()).scale(-fist.z));
    }

    @SubscribeEvent
    static void extract(ExtractLevelRenderStateEvent event) {
        ClientLevel level = event.getLevel();
        Camera view = event.getCamera();
        camera = view.position();
        HANDS.clear();
        firstPerson = firstPersonSculk = null;
        if (AbilityEffects.ACTING.isEmpty() && AbilityEffects.SHOTS.isEmpty() && AbilityEffects.WAVES.isEmpty() && AbilityEffects.BOOMS.isEmpty() && AbilityEffects.FIELDS.isEmpty()) return;
        float partial = event.getDeltaTracker().getGameTimeDeltaPartialTick(false), now = AbilityEffects.time + partial;
        Drawn drawn = new Drawn(new ArrayList<>(), new ArrayList<>(), new ArrayList<>(), new ArrayList<>(), new ArrayList<>(), new ArrayList<>(), new ArrayList<>(), new ArrayList<>(), camera);
        if (view.entity() instanceof Player self && !view.isDetached()) {
            firstPerson = firstPersonHand(self, view, now, false);
            if (Sculk.worn(self)) firstPersonSculk = firstPersonHand(self, view, now, true);
        }

        for (AbilityEffects.Shot shot : AbilityEffects.SHOTS) {
            if (!(level.getEntity(shot.player()) instanceof Player player)) continue;
            drawn.beams.add(new RepulsorDrawing.Beam(shot.player(), player == view.entity() && firstPerson != null, start(player, view, partial, false), shot.end(), shot.charged(), shot.met(), shot.face(),
                    AbilityEffects.time - shot.start(), shot.seed()));
        }
        for (AbilityEffects.Wave wave : AbilityEffects.WAVES) {
            float radius = (now - wave.start()) * (float) ECHO_SPEED;
            drawn.rings.add(new Ring(wave.centre(), radius, Math.clamp((float) (wave.range() + 4 - radius) / 10F, 0F, 1F), wave.colour()));
        }
        for (AbilityEffects.Field field : AbilityEffects.FIELDS) {
            float radius = ModConfig.SYNCED.stasisRange.get().floatValue() * Math.min(1F, (now - field.start()) / 5F), alpha = Math.clamp((field.ends() - now) / 20F, 0F, 0.28F);
            for (int i = -1; i <= 1; i++) drawn.rings.add(new Ring(field.centre().add(0, i * 0.55 * radius, 0), radius * (i == 0 ? 1F : 0.835F), alpha, field.colour()));
        }
        for (AbilityEffects.Boom boom : AbilityEffects.BOOMS) {
            Vec3 from = boom.from();
            boolean own = from == null && firstPerson != null && boom.player() == view.entity().getId();
            if (from == null) {
                if (!(level.getEntity(boom.player()) instanceof Player player)) continue;
                // Out of the open chest; seen through your own eyes it starts below them.
                from = player.getPosition(partial).add(0, player.getBbHeight() * 0.72, 0);
            }
            drawn.howls.add(new Howl(from, boom.end(), new HowlDrawing.Howl(own, AbilityEffects.time - boom.start(), boom.wide(), boom.colour(), boom.met(), ModConfig.CLIENT.lessFlashing.get(), boom.start() * 31 + boom.player())));
        }
        AbilityEffects.ACTING.forEach((id, acting) -> {
            if (!(level.getEntity(id) instanceof Player player) || player.isInvisible()) return;
            if (now < acting.hushed) drawn.rings.add(new Ring(player.getPosition(partial), ModConfig.SYNCED.hushRange.get().floatValue(), Math.min(0.22F, (acting.hushed - now) * 0.02F), AbilityEffects.colour(player)));
            // From inside only a hint of it, or they could not see for seconds.
            if (now < acting.bulwark) for (int i = 0; i < 3; i++) drawn.rings.add(new Ring(player.getPosition(partial).add(0, 0.05 + i * 0.6, 0), 1.15F, Math.min(player == view.entity() && firstPerson != null ? 0.04F : 0.18F, (acting.bulwark - now) * 0.03F), AbilityEffects.glow(player)));
            boolean twin = Sculk.worn(player);
            Vec3 hand = start(player, view, partial, false), other = twin ? start(player, view, partial, true) : hand;
            int colour = AbilityEffects.colour(player);
            if (acting.lance >= 0) drawn.orbs.add(new RepulsorDrawing.Orb(id, player == view.entity() && firstPerson != null, hand, player.getViewVector(partial), Acting.charge(acting.lance, now, CHARGE_TICKS), AbilityEffects.time - acting.lance));
            if (acting.cut >= 0 && CutterBeam.on(player)) {
                CutterBeam.End end = CutterBeam.end(player, acting, partial);
                boolean own = player == view.entity() && firstPerson != null;
                SuitPaint paint = ModAttachments.form(player).colours();
                if (Cutter.dust(player)) drawn.streams.add(new DustStream.Stream(id, own, hand, end.at(), end.solid(), end.face(), paint.primary(), paint.glow(), (float) Cutter.range(player) * 16F,
                        CutterBeam.warm(acting, now), now - acting.cut, light(level, hand)));
                else drawn.lasers.add(new CutterDrawing.Laser(id, own, hand, end.at(), end.solid(), end.face(), tint(player), CutterBeam.warm(acting, now), now - acting.cut));
            }
            if (Acting.progress(acting.lashed, now, WHIP_LIFE) >= 0) {
                drawn.whips.add(new Whip(id, hand, now - acting.lashed, acting.lashYaw, acting.lashPitch, (float) lashRange(player), colour, light(level, player.getEyePosition())));
            }
            if (acting.fuse >= 0 || now < acting.confluenceEnds) seam(drawn, player, acting, now, partial, colour, player == view.entity() && firstPerson != null);
            if (now < acting.crossEnds + Acting.Rope.BACK) cross(level, drawn, player, acting, now, partial, hand, other, colour, player == view.entity() && firstPerson != null);
            Acting.Rope rope = acting.rope;
            if (rope == null) return;
            Entity target = rope.target < 0 ? null : level.getEntity(rope.target);
            Vec3 grip = target == null ? rope.lastGrip : target.getPosition(partial).add(0, target.getBbHeight() / 2, 0);
            float age = now - rope.start, distance = (float) grip.distanceTo(other);
            float out = Math.min(1F, age * (float) TENDRIL_SPEED / Math.max(0.1F, rope.length));
            float reached = age - rope.length / (float) TENDRIL_SPEED;
            // Thrown it is a loose wave, taut it only hums for a moment, close to the grip it hangs.
            float wobble = reached < 0 ? 0.3F * (1F - out * 0.6F) : 0.09F * (float) Math.exp(-reached * 0.35F);
            float sag = reached < 0 ? 0F : Math.clamp((4F - distance) * 0.12F, 0F, 0.35F) + 0.012F * distance;
            boolean holds = reached >= 0 && !rope.miss;
            if (rope.end >= 0) {
                float back = Math.clamp((now - rope.end) / Acting.Rope.BACK, 0F, 1F);
                out *= 1F - back * back;
                wobble = 0.35F * back;
                sag += 0.5F * back;
                holds = false;
            }
            if (out <= 0.02F) return;
            drawn.cords.add(new Cord(key(id, twin), other, grip, out, wobble, sag, age, holds, rope.face == null ? null : Vec3.atLowerCornerOf(rope.face.getUnitVec3i()),
                    target == null ? null : new Vec3(target.getBbWidth() / 2, target.getBbHeight(), 0), colour, light(level, other), light(level, grip)));
        });
        event.getRenderState().setRenderData(KEY, drawn);
    }

    /** The line down the chest of a SculTech suit comes open: a light that grows, and during a Confluence rings that run inwards. */
    private static void seam(Drawn drawn, Player player, Acting acting, float now, float partial, int colour, boolean own) {
        Vec3 chest = player.getPosition(partial).add(0, player.getBbHeight() * 0.7, 0).add(Aim.look(Mth.rotLerp(partial, player.yBodyRotO, player.yBodyRot), 0F).scale(0.35));
        boolean all = acting.fuse < 0;
        float age = now - (all ? acting.confluence : acting.fuse), charge = all ? 1F : Math.min(1F, age / Fusion.HOLD);
        if (!own) drawn.orbs.add(new RepulsorDrawing.Orb(player.getId() + SEAM, false, chest, player.getViewVector(partial), charge, (int) age));
        if (!all) return;
        float range = ModConfig.SYNCED.confluenceRange.get().floatValue();
        for (int i = 0; i < 3; i++) {
            float in = Mth.frac(age / 20F + i / 3F);
            drawn.rings.add(new Ring(player.getPosition(partial), range * (1F - in), 0.3F * in * Math.min(1F, age / 6F), i == 1 ? AbilityEffects.glow(player) : colour));
        }
    }

    /** A cord to each of them, and the laser that runs across them, all in half a second. */
    private static void cross(ClientLevel level, Drawn drawn, Player player, Acting acting, float now, float partial, Vec3 hand, Vec3 other, int colour, boolean own) {
        float age = now - acting.crossed, back = Math.clamp((now - acting.crossEnds) / Acting.Rope.BACK, 0F, 1F);
        List<Vec3> ends = new ArrayList<>();
        for (int id : acting.crossing) {
            if (!(level.getEntity(id) instanceof LivingEntity target) || !target.isAlive()) continue;
            Vec3 grip = target.getPosition(partial).add(0, target.getBbHeight() / 2, 0);
            ends.add(grip);
            float distance = (float) grip.distanceTo(other), out = Math.min(1F, age * (float) TENDRIL_SPEED / Math.max(0.1F, distance)) * (1F - back * back);
            if (out > 0.02F) drawn.cords.add(new Cord(key(player.getId(), true), other, grip, out, out < 1F ? 0.25F : 0.05F, 0.012F * distance, age + id % 7, out >= 1F, null, new Vec3(target.getBbWidth() / 2, target.getBbHeight(), 0), colour, light(level, other), light(level, grip)));
        }
        if (ends.isEmpty() || back > 0F || age < 3F) return;
        float across = Math.abs(Mth.positiveModulo(age / 10F, 2F) - 1F) * (ends.size() - 1);
        int first = Math.min((int) across, ends.size() - 1), next = Math.min(first + 1, ends.size() - 1);
        Vec3 end = ends.get(first).lerp(ends.get(next), across - first);
        drawn.lasers.add(new CutterDrawing.Laser(player.getId(), own, hand, end, true, null, tint(player), 1F, age));
    }

    private static int tint(Player player) {
        int glow = ModAttachments.form(player).colours().glow();
        return glow == 0 && Sculk.worn(player) ? dev.scultech.silt.SculTechItem.AMBER : glow;
    }

    private static Vec3 start(Player player, Camera view, float partial, boolean sculk) {
        Vec3 own = sculk ? firstPersonSculk : firstPerson;
        return player == view.entity() && own != null ? own : guess(player, partial, sculk);
    }

    private static int light(ClientLevel level, Vec3 at) {
        return LightCoordsUtil.getLightCoords(level, BlockPos.containing(at));
    }

    @SubscribeEvent
    static void submit(SubmitCustomGeometryEvent event) {
        Drawn drawn = event.getLevelRenderState().getRenderData(KEY);
        if (drawn == null) return;
        SubmitNodeCollector collector = event.getSubmitNodeCollector();
        PoseStack pose = event.getPoseStack();
        for (RepulsorDrawing.Beam beam : drawn.beams) at(pose, drawn, exact(beam.id(), beam.hand()), origin -> RepulsorDrawing.beam(collector, pose, beam, relative(beam.end(), origin)));
        for (CutterDrawing.Laser laser : drawn.lasers) at(pose, drawn, exact(laser.id(), laser.hand()), origin -> CutterDrawing.draw(collector, pose, laser, relative(laser.end(), origin)));
        for (DustStream.Stream stream : drawn.streams) at(pose, drawn, exact(stream.id(), stream.hand()), origin -> DustStream.draw(collector, pose, stream, relative(stream.end(), origin)));
        for (RepulsorDrawing.Orb orb : drawn.orbs) at(pose, drawn, exact(orb.id(), orb.hand()), origin -> RepulsorDrawing.orb(collector, pose, orb));
        for (Whip whip : drawn.whips) at(pose, drawn, exact(whip.id, whip.hand), origin -> whip(collector, pose, whip, relative(drawn.camera, origin)));
        for (Cord cord : drawn.cords) at(pose, drawn, exact(cord.id, cord.hand), origin -> cord(collector, pose, cord, origin));
        for (Howl howl : drawn.howls) at(pose, drawn, howl.from, origin -> HowlDrawing.draw(collector, pose, howl.look, relative(howl.to, origin)));
        for (Ring ring : drawn.rings) at(pose, drawn, ring.centre, origin -> ring(collector, pose, ring));
    }

    private static Vec3 exact(int player, Vec3 guess) {
        Vec3 seen = firstPerson != null && (guess == firstPerson || guess == firstPersonSculk) ? null : HANDS.get(player);
        return seen != null && seen.distanceToSqr(guess) < 9 ? seen : guess;
    }

    private static void at(PoseStack pose, Drawn drawn, Vec3 origin, java.util.function.Consumer<Vec3> draw) {
        pose.pushPose();
        pose.translate(origin.subtract(drawn.camera));
        draw.accept(origin);
        pose.popPose();
    }

    private static Vector3f relative(Vec3 point, Vec3 origin) {
        return point.subtract(origin).toVector3f();
    }

    // ---- symbiote ----

    /** How far round the whip is at that age, in degrees to the right. */
    private static float swing(float age) {
        float t = Math.clamp(age / (LASH_TICKS + 0.5F), 0F, 1F);
        return 112F - 224F * (t * t * (3F - 2F * t));
    }

    private static Vector3f whipPoint(Whip whip, float age, float s) {
        // The tip follows late, that is what makes it a whip.
        float angle = whip.yaw + swing(age - 1.7F * s * s);
        float reach = whip.range * Math.min(1F, 0.35F + age / 2F) * (1F - Math.clamp((age - 5F) / (WHIP_LIFE - 5F), 0F, 1F));
        float level = Mth.cos((angle - whip.yaw) * Mth.DEG_TO_RAD); // the tilt of the look counts ahead, not at the sides
        Vector3f way = Aim.look(angle, whip.pitch * 0.8F * Math.max(0F, level)).toVector3f();
        return way.mul(reach * s).add(0F, 0.32F * Mth.sin(s * Mth.PI) - 0.18F * s, 0F);
    }

    private static void whip(SubmitNodeCollector collector, PoseStack pose, Whip whip, Vector3f eye) {
        int n = 26;
        Vector3f[] line = new Vector3f[n + 1];
        for (int i = 0; i <= n; i++) line[i] = whipPoint(whip, whip.age, i / (float) n);
        // Slim where it leaves the hand, so it does not fill the view in first person.
        flesh(collector, pose, line, s -> (0.13F - 0.075F * s) * Math.min(1F, 0.45F + s * 2.2F), whip.colour, whip.light, whip.light);
        blade(collector, pose, line, 0.62F, whip.light);
        // The air it cut.
        int steps = 18;
        float fade = Math.clamp((WHIP_LIFE - 1.5F - whip.age) / 4F, 0F, 1F) * Math.min(1F, whip.age);
        if (fade <= 0F) return;
        Vector3f[][] trail = new Vector3f[steps + 1][4];
        for (int k = 0; k <= steps; k++) for (int i = 0; i < 4; i++) trail[k][i] = whipPoint(whip, Math.max(0F, whip.age - k * 0.12F), 0.55F + 0.15F * i);
        collector.submitCustomGeometry(pose, Glow.TYPE, (last, buffer) -> {
            for (int k = 0; k < steps; k++) {
                for (int i = 0; i < 3; i++) {
                    float a = fade * 0.32F * (1F - k / (float) steps), b = fade * 0.32F * (1F - (k + 1) / (float) steps), in = i / 3F, on = (i + 1) / 3F;
                    Strokes.quad(last, buffer, trail[k][i], Strokes.colour(whip.colour, a * in * in), trail[k][i + 1], Strokes.colour(whip.colour, a * on * on),
                            trail[k + 1][i + 1], Strokes.colour(whip.colour, b * on * on), trail[k + 1][i], Strokes.colour(whip.colour, b * in * in));
                }
            }
        });
    }

    static void flesh(SubmitNodeCollector collector, PoseStack pose, Vector3f[] line, Strokes.Width radius, int colour, int lightA, int lightB) {
        collector.submitCustomGeometry(pose, FLESH, (last, buffer) -> Strokes.flesh(last, buffer, line, radius, 1F, -1, lightA, lightB));
        collector.submitCustomGeometry(pose, VEINS, (last, buffer) -> Strokes.flesh(last, buffer, line, s -> radius.at(s) * 1.02F, 1F, 0xFF000000 | colour, lightA, lightB));
    }

    /** A hooked bone at the end of the line. */
    private static void blade(SubmitNodeCollector collector, PoseStack pose, Vector3f[] line, float length, int light) {
        int n = line.length - 1;
        Vector3f tip = line[n], way = new Vector3f(tip).sub(line[n - 2]);
        if (way.lengthSquared() < 1.0E-6F) return;
        way.normalize();
        Vector3f bend = new Vector3f(line[n - 2]).sub(line[n - 5]);
        bend = bend.lengthSquared() < 1.0E-6F ? new Vector3f() : new Vector3f(way).sub(bend.normalize()).mul(0.6F);
        Vector3f[] bone = new Vector3f[6];
        for (int i = 0; i < 6; i++) {
            float s = i / 5F;
            bone[i] = new Vector3f(way).mul(length * (s - 0.15F)).add(new Vector3f(bend).mul(length * s * s)).add(tip);
        }
        collector.submitCustomGeometry(pose, BONE, (last, buffer) -> Strokes.flesh(last, buffer, bone, s -> s < 0.25F ? 0.05F + 0.3F * s : 0.125F * (1F - s) / 0.75F + 0.002F, 0.4F, -1, light, light));
    }

    private static void cord(SubmitNodeCollector collector, PoseStack pose, Cord cord, Vec3 origin) {
        Vector3f way = relative(cord.grip, origin).mul(cord.out);
        float distance = way.length();
        if (distance < 0.05F) return;
        Vector3f dir = new Vector3f(way).div(distance);
        Vector3f u = (Math.abs(dir.y) < 0.95F ? new Vector3f(0, 1, 0) : new Vector3f(1, 0, 0)).cross(dir).normalize(), v = new Vector3f(dir).cross(u);
        int n = Math.clamp((int) (distance * 2.5F), 8, 48);
        Vector3f[] line = new Vector3f[n + 1];
        for (int i = 0; i <= n; i++) {
            float s = i / (float) n, along = s * distance, still = Math.min(1F, Math.min(s, 1F - s * 0.8F) * 4F);
            float wave = cord.wobble * still, phase = along * 1.5F - cord.age * 1.9F;
            line[i] = new Vector3f(way).mul(s).add(new Vector3f(u).mul(Mth.cos(phase) * wave)).add(new Vector3f(v).mul(Mth.sin(phase) * wave))
                    .sub(0F, cord.sag * 4F * s * (1F - s), 0F);
        }
        // Thinner when long and under tension, thick where it grows out of the arm. A muscle running along it while it pulls.
        float thin = 0.055F + 0.02F / (1F + distance * 0.1F);
        flesh(collector, pose, line, s -> thin + 0.05F * Math.max(0F, 1F - s * distance / 1.2F)
                + (cord.holds ? 0.018F * Math.max(0F, Mth.sin(s * distance * 1.1F + cord.age * 0.9F)) : 0F), cord.colour, cord.lightA, cord.lightB);
        Vector3f end = line[n];
        if (!cord.holds) {
            blade(collector, pose, line, 0.34F, cord.lightB);
        } else if (cord.wrap != null) {
            // Around the middle of what it caught, one and a half times.
            Vector3f[] coil = new Vector3f[25];
            float start = (float) Mth.atan2(-dir.z, -dir.x), radius = (float) cord.wrap.x * 1.15F + 0.06F;
            for (int i = 0; i < coil.length; i++) {
                float s = i / 24F, a = start + s * Mth.TWO_PI * 1.6F;
                coil[i] = new Vector3f(Mth.cos(a) * radius, (0.16F - 0.32F * s) * (float) cord.wrap.y, Mth.sin(a) * radius).add(end);
            }
            flesh(collector, pose, coil, s -> 0.07F * (1F - 0.8F * s), cord.colour, cord.lightB, cord.lightB);
        } else {
            // Five claws dug into the block.
            Vector3f normal = cord.face == null ? new Vector3f(dir).negate() : cord.face.toVector3f();
            Vector3f a = (Math.abs(normal.y) < 0.9F ? new Vector3f(0, 1, 0) : new Vector3f(1, 0, 0)).cross(normal).normalize(), b = new Vector3f(normal).cross(a);
            float spread = Math.min(1F, (cord.age * (float) TENDRIL_SPEED - distance) / 12F + 0.4F);
            for (int k = 0; k < 5; k++) {
                float angle = Mth.TWO_PI * k / 5 + 0.5F;
                Vector3f side = new Vector3f(a).mul(Mth.cos(angle)).add(new Vector3f(b).mul(Mth.sin(angle)));
                Vector3f[] claw = new Vector3f[6];
                for (int i = 0; i < 6; i++) {
                    float s = i / 5F;
                    claw[i] = new Vector3f(side).mul(0.34F * s * spread).add(new Vector3f(normal).mul(0.02F + 0.13F * Mth.sin(s * Mth.PI) - 0.06F * s)).add(end);
                }
                flesh(collector, pose, claw, s -> 0.055F * (1F - 0.75F * s), cord.colour, cord.lightB, cord.lightB);
            }
        }
    }

    /** A low wall of light running outwards over the ground. */
    private static void ring(SubmitNodeCollector collector, PoseStack pose, Ring ring) {
        int n = 64;
        collector.submitCustomGeometry(pose, Glow.TYPE, (last, buffer) -> {
            for (int band = 0; band < 3; band++) {
                float radius = ring.radius - band * 1.1F, alpha = ring.alpha * (band == 0 ? 0.8F : 0.3F / band), high = band == 0 ? 1.5F : 0.8F;
                if (radius <= 0.2F) continue;
                for (int i = 0; i < n; i++) {
                    float a = Mth.TWO_PI * i / n, b = Mth.TWO_PI * (i + 1) / n;
                    Vector3f p = new Vector3f(Mth.cos(a) * radius, 0.02F, Mth.sin(a) * radius), q = new Vector3f(Mth.cos(b) * radius, 0.02F, Mth.sin(b) * radius);
                    int low = Strokes.colour(ring.colour, alpha), none = Strokes.colour(ring.colour, 0F);
                    Strokes.quad(last, buffer, p, low, q, low, new Vector3f(q).add(0, high, 0), none, new Vector3f(p).add(0, high, 0), none);
                    Vector3f p2 = new Vector3f(p).mul(1F - 0.5F / radius, 1F, 1F - 0.5F / radius), q2 = new Vector3f(q).mul(1F - 0.5F / radius, 1F, 1F - 0.5F / radius);
                    Strokes.quad(last, buffer, p, low, q, low, q2, none, p2, none); // and along the ground
                }
            }
        });
    }

    private AbilityDrawing() {}
}
