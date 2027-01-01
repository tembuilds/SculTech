package dev.scultech.client.render.symbiote;

import dev.scultech.client.render.ThreatSense;
import dev.scultech.form.FormType;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;

/**
 * The tendrils on the back. Chains that are pulled towards a living pose but have weight, so they trail behind, swing out in turns and settle.
 * Simulated in the world once per client tick, handed to the renderer in the player's model space (pixels, +y down, -z front).
 */
public final class Tendrils {
    private static final float PIXEL = 0.9375F / 16F; // of a player, in blocks

    /** @param side 1 left, -1 right, @param x,y,z root on the trunk, @param pitch upwards at the root, @param curl how much it bends down along the way */
    record Kind(float side, float x, float y, float z, int segments, float length, float thick, float pitch, float curl, float outwards, float lift) {}

    private static final Kind[] REAVER = {
            new Kind(1, 2.6F, 0.5F, 5.2F, 9, 19F, 1.25F, 1.25F, -2.5F, 0.55F, 0.9F),
            new Kind(-1, -2F, 0F, 5.4F, 8, 16F, 1.1F, 1.35F, -2.7F, 0.6F, 1.1F)};
    private static final Kind[] STALKER = {
            new Kind(1, 2.2F, 2F, 2.8F, 15, 35F, 0.85F, 1.0F, -2.9F, 0.5F, 1.7F),
            new Kind(-1, -2.2F, 1.6F, 2.8F, 14, 32F, 0.85F, 1.15F, -3.1F, 0.55F, 1.8F),
            new Kind(1, 1.4F, 6.5F, 2.4F, 10, 20F, 0.6F, 0.2F, -1.4F, 0.35F, 1.5F),
            new Kind(-1, -1.4F, 6F, 2.4F, 11, 22F, 0.6F, 0.35F, -1.6F, 0.3F, 1.6F)};

    private static final Kind[] HOWLER = {
            new Kind(1, 1.6F, 0.4F, 4.4F, 10, 17F, 0.6F, 1.5F, -3.2F, 0.3F, 0.8F),
            new Kind(-1, -1.6F, 0.4F, 4.4F, 10, 17F, 0.6F, 1.5F, -3.2F, 0.3F, 0.8F)};
    private static final Kind[] BROOD = {
            new Kind(1, 4F, 4F, 5F, 8, 14F, 1F, 0.3F, -1.9F, 0.8F, 0.6F),
            new Kind(-1, -4.2F, 5F, 5F, 9, 16F, 1.05F, 0.2F, -1.8F, 0.8F, 0.6F),
            new Kind(1, 2F, 9F, 4.4F, 7, 11F, 0.75F, -0.2F, -1.1F, 0.4F, 0.5F)};

    /** As many pieces as {@link Limbs} needs for a long reach. The upper two over the shoulders, the lower two down to the ground. */
    private static final Kind[] GRAPPLER = {
            new Kind(1, 3F, 1.6F, 4.4F, 18, 36F, 1.7F, 1.15F, -2.6F, 0.75F, 0.9F),
            new Kind(-1, -3F, 1.6F, 4.4F, 18, 34F, 1.7F, 1.25F, -2.8F, 0.7F, 1.0F),
            new Kind(1, 2.6F, 8.4F, 3.6F, 18, 32F, 1.5F, 0.1F, -1.3F, 0.85F, 0.8F),
            new Kind(-1, -2.6F, 8.4F, 3.6F, 18, 33F, 1.5F, 0.2F, -1.5F, 0.8F, 0.75F)};

    /** Of the SculTech suit: both on the half that is sculk, folded along the back. */
    private static final Kind[] SCULTECH = {
            new Kind(1, 2F, 1.2F, 2.8F, 11, 19F, 0.85F, 0.75F, -2.9F, 0.35F, 0.9F),
            new Kind(1, 3F, 3.6F, 2.8F, 9, 14F, 0.7F, 0.2F, -1.9F, 0.7F, 0.6F)};

    static Kind[] kinds(FormType worn) {
        return switch (worn) {
            case GRAPPLER -> GRAPPLER;
            case STALKER -> STALKER;
            case HOWLER -> HOWLER;
            case BROOD -> BROOD;
            case SCULTECH -> SCULTECH;
            default -> REAVER;
        };
    }

    private static final class Chain {
        final Vec3[] now, before;
        final Vector3f[] shown, shownBefore;

        Chain(int points) {
            now = new Vec3[points];
            before = new Vec3[points];
            shown = new Vector3f[points];
            shownBefore = new Vector3f[points];
        }
    }

    private static final class Back {
        FormType worn;
        Chain[] chains;
        Vec3 position;
    }

    private static final Map<UUID, Back> BACKS = new HashMap<>();

    private Tendrils() {}

    public static void clear() {
        BACKS.clear();
        Limbs.clear();
    }

    /** Client tick, every visible player who wears a symbiote or the SculTech suit. */
    public static void tick(Player player, FormType worn) {
        Back back = BACKS.computeIfAbsent(player.getUUID(), id -> new Back());
        Kind[] kinds = kinds(worn);
        Vec3 position = player.position();
        boolean fresh = back.worn != worn || back.position == null || back.position.distanceToSqr(position) > 16;
        if (fresh) {
            back.worn = worn;
            back.chains = new Chain[kinds.length];
            for (int i = 0; i < kinds.length; i++) back.chains[i] = new Chain(kinds[i].segments + 1);
        }
        back.position = position;
        float yaw = player.yBodyRot * Mth.DEG_TO_RAD, threat = ThreatSense.toLeft(player);
        double floor = player.onGround() ? position.y + 0.06 : -1.0E9;
        for (int i = 0; i < kinds.length; i++) step(back.chains[i], kinds[i], position, yaw, player.tickCount, threat, floor, fresh, worn == FormType.SCULTECH ? 0.5 : 0.74);
        if (worn == FormType.GRAPPLER) Limbs.tick(player);
    }

    /** Where the ends are right now, in the world. */
    static Vec3 @Nullable [] tips(Player player) {
        Back back = BACKS.get(player.getUUID());
        if (back == null || back.chains == null) return null;
        Vec3[] tips = new Vec3[back.chains.length];
        for (int i = 0; i < tips.length; i++) tips[i] = back.chains[i].now[back.chains[i].now.length - 1];
        return tips;
    }

    /** @param keeps of its speed each tick. With the grip at the root more than 1 in all, it would run ahead of whoever flies. */
    private static void step(Chain chain, Kind kind, Vec3 position, float yaw, int age, float threat, double floor, boolean fresh, double keeps) {
        Vector3f[] pose = pose(kind, age, threat);
        double segment = kind.length / kind.segments * PIXEL;
        for (int i = 0; i < pose.length; i++) {
            Vec3 wanted = world(pose[i], position, yaw);
            if (fresh || i == 0) {
                chain.before[i] = fresh ? wanted : chain.now[i];
                chain.now[i] = wanted;
            } else {
                // The root obeys, the tip mostly has a will of its own.
                double grip = Mth.lerp((double) i / kind.segments, 0.42, 0.13);
                Vec3 speed = chain.now[i].subtract(chain.before[i]).scale(keeps);
                chain.before[i] = chain.now[i];
                Vec3 next = chain.now[i].add(speed).add(wanted.subtract(chain.now[i]).scale(grip));
                Vec3 way = next.subtract(chain.now[i - 1]);
                next = way.lengthSqr() < 1.0E-8 ? wanted : chain.now[i - 1].add(way.normalize().scale(segment));
                chain.now[i] = next.y < floor ? new Vec3(next.x, floor, next.z) : next;
            }
            Vector3f local = local(chain.now[i], position, yaw);
            chain.shownBefore[i] = fresh ? local : chain.shown[i];
            chain.shown[i] = local;
        }
    }

    /** Where the chain would like to be. */
    private static Vector3f[] pose(Kind kind, float age, float threat) {
        Vector3f[] points = new Vector3f[kind.segments + 1];
        points[0] = new Vector3f(kind.x, kind.y, kind.z);
        float step = kind.length / kind.segments;
        // Up and towards the enemy on that side; the other one only listens.
        float alarm = threat == 0F ? 0F : Math.clamp(Math.abs(threat) * 1.3F + 0.25F, 0F, 1F) * (threat * kind.side > 0F ? 1F : 0.4F);
        float phase = kind.side * 1.7F + kind.segments;
        for (int i = 1; i <= kind.segments; i++) {
            float u = (float) i / kind.segments;
            float wave = 0.34F * Mth.sin(age * 0.075F - u * 4.2F + phase) * u + 0.12F * Mth.sin(age * 0.19F - u * 7F + phase);
            float pitch = kind.pitch + kind.curl * u + kind.lift * Math.max(0F, u - 0.55F) * 2.2F + wave;
            float outwards = kind.outwards + 0.5F * u + 0.28F * Mth.sin(age * 0.053F - u * 3F + phase * 2F);
            if (alarm > 0F) {
                float shiver = 0.09F * Mth.sin(age * 2.1F + u * 11F + phase) * alarm;
                pitch = Mth.lerp(alarm * 0.85F, pitch, 1.35F - 0.9F * u * u + shiver);
                outwards = Mth.lerp(alarm * 0.85F, outwards, 0.75F + 1.5F * u + shiver);
            }
            float level = Mth.cos(pitch);
            points[i] = new Vector3f(points[i - 1]).add(kind.side * Mth.sin(outwards) * level * step, -Mth.sin(pitch) * step, Mth.cos(outwards) * level * step);
        }
        return points;
    }

    static Vec3 world(Vector3f p, Vec3 position, float yaw) {
        double left = p.x * PIXEL, up = (24F - p.y) * PIXEL, behind = p.z * PIXEL, sin = Mth.sin(yaw), cos = Mth.cos(yaw);
        return position.add(left * cos + behind * sin, up, left * sin - behind * cos);
    }

    static Vector3f local(Vec3 at, Vec3 position, float yaw) {
        double x = at.x - position.x, y = at.y - position.y, z = at.z - position.z, sin = Mth.sin(yaw), cos = Mth.cos(yaw);
        return new Vector3f((float) (x * cos + z * sin) / PIXEL, 24F - (float) y / PIXEL, (float) (x * sin - z * cos) / PIXEL);
    }

    /** Without weight: just where the chains would like to be. */
    static Vector3f[][] still(FormType worn, float age) {
        Kind[] kinds = kinds(worn);
        Vector3f[][] all = new Vector3f[kinds.length][];
        for (int i = 0; i < all.length; i++) all[i] = pose(kinds[i], age, 0F);
        return all;
    }

    /** One polyline per tendril for this frame, or null before the first tick. */
    static Vector3f @Nullable [][] shown(Player player, float partialTick) {
        Back back = BACKS.get(player.getUUID());
        if (back == null || back.chains == null) return null;
        Vector3f[][] all = new Vector3f[back.chains.length][];
        for (int i = 0; i < all.length; i++) {
            Chain chain = back.chains[i];
            all[i] = new Vector3f[chain.shown.length];
            for (int k = 0; k < all[i].length; k++) all[i][k] = new Vector3f(chain.shownBefore[k]).lerp(chain.shown[k], partialTick);
        }
        return back.worn == FormType.GRAPPLER ? Limbs.bend(player, all, partialTick) : all;
    }
}
