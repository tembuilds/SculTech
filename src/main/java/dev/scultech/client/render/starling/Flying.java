package dev.scultech.client.render.starling;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.scultech.client.ability.CutterBeam;
import dev.scultech.client.flight.FlightControl;
import dev.scultech.client.render.FormPoses;
import dev.scultech.form.FlightMode;
import dev.scultech.registry.ModAttachments;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel.ArmPose;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderPlayerEvent;
import org.joml.Quaternionf;
import org.jspecify.annotations.Nullable;

/** What every flying player's body is doing, followed tick by tick on each client from the mode the server says and from how they really move. */
public final class Flying {
    private static final Map<Integer, Flying> ALL = new HashMap<>();
    private static final int AIR = 0, FLAT = 1, TUCK = 2, SINK = 3, LEAN = 4, BANK = 5, AIM = 6, JET = 7, VALUES = 8;
    private static final float MOST_BANK = 35F;
    /** Places of the last ticks, for the trail of a boost. */
    static final int PAST = 9;

    private final float[] before = new float[VALUES], now = new float[VALUES];
    private float yawBefore, yaw;
    /** Blocks per tick, smoothed. */
    private double vx, vy, vz;
    /** Ticks since they were fast, and since they came down from that. */
    private int slowFor = 100, landed = 100;
    /** Newest first, x y z. A NaN: no thrust then. */
    final double[] past = new double[PAST * 3];
    boolean trail;

    private Flying() {}

    public static void clear() {
        ALL.clear();
    }

    /** Client tick, once for everybody. */
    public static void tick(ClientLevel level) {
        for (Player player : level.players()) {
            FlightMode mode = FlightControl.mode(player);
            Flying flying = ALL.get(player.getId());
            if (flying == null) {
                if (mode == FlightMode.NONE && !(CutterBeam.on(player) && ModAttachments.form(player).ready())) continue;
                ALL.put(player.getId(), flying = new Flying());
                flying.yaw = player.yBodyRot;
                java.util.Arrays.fill(flying.past, Double.NaN);
            }
            flying.tick(player, mode);
        }
        ALL.entrySet().removeIf(entry -> !(level.getEntity(entry.getKey()) instanceof Player) || entry.getValue().over());
    }

    static @Nullable Flying of(Player player) {
        return ALL.get(player.getId());
    }

    private boolean over() {
        return now[AIR] < 0.01F && now[AIM] < 0.01F && now[JET] < 0.1F && landed > 14 && !trail;
    }

    private void tick(Player player, FlightMode mode) {
        System.arraycopy(now, 0, before, 0, VALUES);
        yawBefore = yaw;
        double x = player.getX() - player.xo, y = player.getY() - player.yo, z = player.getZ() - player.zo;
        if (x * x + y * y + z * z > 64) x = y = z = 0; // a teleport
        vx += (x - vx) * 0.45;
        vy += (y - vy) * 0.45;
        vz += (z - vz) * 0.45;
        float flat = (float) Math.sqrt(vx * vx + vz * vz), speed = (float) Math.sqrt(vx * vx + vy * vy + vz * vz);
        boolean air = mode != FlightMode.NONE, fast = mode == FlightMode.FLY || mode == FlightMode.BOOST, aims = CutterBeam.on(player);

        if (landed < 100) landed++;
        if (mode == FlightMode.NONE && player.onGround() && slowFor < 6) landed = 0;
        slowFor = fast && speed > 0.6F ? 0 : mode == FlightMode.NONE && player.onGround() ? 100 : slowFor + 1;
        if (air || landed > 4 && flat > 0.12F) landed = Math.max(landed, 8); // up again at once if they go on

        // The body turns the way it flies, and towards the target while the laser burns.
        float wanted = aims ? player.getYHeadRot() : fast && flat > 0.15F ? (float) (Mth.atan2(vz, vx) * Mth.RAD_TO_DEG) - 90F : player.yBodyRot;
        yaw += Mth.wrapDegrees(wanted - yaw) * (air ? 0.4F : 0.8F);
        float turn = Mth.wrapDegrees(yaw - yawBefore);

        float lean = 0F;
        if (fast) lean = (90F - (float) (Mth.atan2(vy, flat) * Mth.RAD_TO_DEG)) * Math.min(1F, speed / 0.45F);
        else if (mode == FlightMode.HOVER) lean = Math.clamp((float) (vz * Mth.cos(yaw * Mth.DEG_TO_RAD) - vx * Mth.sin(yaw * Mth.DEG_TO_RAD)) / 0.3F, -0.6F, 1F) * 20F;
        if (aims) lean = Math.min(lean, MOST_BANK);
        float bank = fast ? Math.clamp(turn * (mode == FlightMode.BOOST ? 7F : 4F), -MOST_BANK, MOST_BANK) : 0F;
        float jet = switch (mode) {
            case NONE -> 0F;
            case HOVER -> 6F + Math.clamp((float) vy * 14F, -3F, 4F);
            case FLY -> 10F;
            case BOOST -> 18F;
            case SINK -> 2F;
        };
        ease(AIR, air ? 1F : 0F, air ? 0.3F : 0.45F);
        ease(FLAT, fast ? aims ? 0.3F : 1F : 0F, 0.28F);
        ease(TUCK, mode == FlightMode.BOOST ? 1F : 0F, 0.3F);
        ease(SINK, mode == FlightMode.SINK ? 1F : 0F, 0.3F);
        ease(LEAN, lean * Mth.DEG_TO_RAD, air ? 0.3F : 0.6F);
        ease(BANK, bank * Mth.DEG_TO_RAD, 0.25F);
        ease(AIM, aims ? 1F : 0F, 0.45F);
        ease(JET, jet, 0.4F);

        System.arraycopy(past, 0, past, 3, past.length - 3);
        double dx = player.getX() - past[3], dy = player.getY() - past[4], dz = player.getZ() - past[5];
        if (dx * dx + dy * dy + dz * dz > 64) java.util.Arrays.fill(past, 3, past.length, Double.NaN); // a teleport: no trail across the gap
        boolean boosting = mode == FlightMode.BOOST && speed > 0.8F;
        past[0] = boosting ? player.getX() : Double.NaN;
        past[1] = player.getY();
        past[2] = player.getZ();
        trail = false;
        for (int i = 0; i < PAST; i++) trail |= !Double.isNaN(past[i * 3]);
    }

    private void ease(int value, float wanted, float share) {
        now[value] += (wanted - now[value]) * share;
    }

    private float at(int value, float partial) {
        return Mth.lerp(partial, before[value], now[value]);
    }

    private FlightPose pose(float partial, float age) {
        return new FlightPose(at(AIR, partial), at(FLAT, partial), at(TUCK, partial), at(SINK, partial), at(LEAN, partial), at(BANK, partial), at(AIM, partial),
                landed > 14 ? 0F : FlightPose.landing(landed + partial), at(JET, partial), Mth.rotLerp(partial, yawBefore, yaw), age);
    }

    // ---- drawing ----

    /** Turns body and head, and takes the arms that have nothing better to do. The first person hand is drawn from the same state, so not there. */
    public static void extract(Player player, AvatarRenderState state) {
        Flying flying = ALL.get(player.getId());
        Minecraft minecraft = Minecraft.getInstance();
        if (flying == null || !ModAttachments.form(player).ready() || state.isPassenger || player == minecraft.getCameraEntity() && minecraft.options.getCameraType().isFirstPerson()) return;
        FlightPose pose = flying.pose(state.partialTick, state.ageInTicks);
        state.setRenderData(FlightPose.KEY, pose);
        float head = state.bodyRot + state.yRot;
        state.bodyRot = Mth.rotLerp(Math.max(pose.air(), pose.aim()), state.bodyRot, pose.yaw());
        state.yRot = Mth.wrapDegrees(head - state.bodyRot);
        state.walkAnimationSpeed *= 1F - Math.max(pose.air(), pose.land());
        if (pose.air() > 0.5F) state.isCrouching = false;
        boolean aims = pose.aim() > 0.05F;
        if (aims && FlightPose.beam(state) == HumanoidArm.RIGHT || free(state, state.rightArmPose, HumanoidArm.RIGHT)) state.rightArmPose = FormPoses.SCENE.getValue();
        if (aims && FlightPose.beam(state) == HumanoidArm.LEFT || free(state, state.leftArmPose, HumanoidArm.LEFT)) state.leftArmPose = FormPoses.SCENE.getValue();
    }

    private static boolean free(AvatarRenderState state, ArmPose pose, HumanoidArm side) {
        return (pose == ArmPose.EMPTY || pose == ArmPose.ITEM) && (state.currentSwing == null || state.currentSwing.hand().asArm(state.mainArm) != side);
    }

    /** The pose that the body is drawn from, and as it was. The game draws the name over the head from the same one, which has to stay upright. */
    private static PoseStack.@Nullable Pose turned;
    private static final PoseStack.Pose upright = new PoseStack().last();

    public static void before(RenderPlayerEvent.Pre<?> event) {
        AvatarRenderState state = event.getRenderState();
        FlightPose pose = state.getRenderData(FlightPose.KEY);
        turned = null;
        if (pose == null || Math.abs(pose.lean()) + Math.abs(pose.bank()) < 0.01F || state.deathTime > 0F || state.hasPose(Pose.SLEEPING)) return;
        turned = event.getPoseStack().last();
        upright.set(turned);
        // Around the middle of the body, which stays where the player is.
        float turn = (180F - state.bodyRot) * Mth.DEG_TO_RAD;
        turned.rotateAround(new Quaternionf().rotateY(turn).rotateX(-pose.lean()).rotateY(pose.bank()).rotateY(-turn), 0F, 0.95F * state.scale, 0F);
    }

    /** Called by the last layer of the body. */
    public static void after() {
        if (turned != null) turned.set(upright);
        turned = null;
    }

    /** Where they were so many ticks ago, counted from the picture. False: without thrust. */
    boolean ago(double ticks, float partial, double[] result) {
        double at = 1 - partial + ticks;
        int i = (int) at;
        if (i + 1 >= PAST || Double.isNaN(past[i * 3]) || Double.isNaN(past[i * 3 + 3])) return false;
        for (int k = 0; k < 3; k++) result[k] = Mth.lerp(at - i, past[i * 3 + k], past[i * 3 + 3 + k]);
        return true;
    }

    /** Which way, for what is beside the trail. */
    Vec3 way() {
        return new Vec3(vx, vy, vz).normalize();
    }
}
