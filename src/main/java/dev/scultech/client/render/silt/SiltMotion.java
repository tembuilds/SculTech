package dev.scultech.client.render.silt;

import dev.scultech.ModConfig;
import dev.scultech.SculTech;
import dev.scultech.ability.Aim;
import dev.scultech.ability.Multitool;
import dev.scultech.client.ability.CutterBeam;
import dev.scultech.client.ability.Shielding;
import dev.scultech.form.FlightMode;
import dev.scultech.form.FormState;
import dev.scultech.form.FormType;
import dev.scultech.form.SuitModule;
import dev.scultech.registry.ModAttachments;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel.ArmPose;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.util.Mth;
import net.minecraft.util.context.ContextKey;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.BeehiveBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.IShearable;
import org.jspecify.annotations.Nullable;

/** What the skin of everybody in a SILT is doing, followed tick by tick on each client: how thick it is and how restless. */
public final class SiltMotion {
    /**
     * @param thick 0..1, of the reserve; @param stir how often the pixels on it have moved;
     * @param hit   ticks since the last blow; @param tool out of the main hand, and @param out how far, 0..1; @param shield the same for that; @param struck ticks since something hit it
     */
    record Pose(float thick, float stir, float hit, SiltTools.Tool tool, float out, float shield, float struck) {
        /** For somebody who is not followed, as in a picture. */
        static final Pose STILL = new Pose(1F, 0F, 100F, SiltTools.Tool.BLADE, 0F, 0F, 100F);
    }

    static final ContextKey<Pose> KEY = new ContextKey<>(SculTech.id("silt_motion"));
    /** Ticks that a blade or pickaxe stays after the last blow. */
    private static final int KEEP = 24;
    private static final Map<Integer, SiltMotion> ALL = new HashMap<>();

    private float thick, thickBefore, stir, stirBefore, yaw, pitch;
    private int still, hit = 100;
    private SiltTools.Tool tool = SiltTools.Tool.BLADE;
    private float out, outBefore, shield, shieldBefore;
    private int idle = KEEP, struck = 100;

    private SiltMotion() {}

    public static void clear() {
        ALL.clear();
        SiltPulse.clear();
        Raids.clear();
    }

    /** Something hit the shield. */
    public static void struck(Player player) {
        SiltMotion motion = ALL.get(player.getId());
        if (motion != null) motion.struck = 0;
    }

    /** 0..1: how far the shield is up. */
    public static float shield(Player player, float partial) {
        SiltMotion motion = ALL.get(player.getId());
        return motion == null ? 0F : Mth.lerp(partial, motion.shieldBefore, motion.shield);
    }

    /** Client tick, once for everybody. */
    public static void tick(ClientLevel level) {
        for (Player player : level.players()) {
            FormState form = ModAttachments.form(player);
            if (!forges(form)) continue;
            SiltMotion motion = ALL.get(player.getId());
            if (motion == null) {
                ALL.put(player.getId(), motion = new SiltMotion());
                motion.thick = motion.thickBefore = share(form);
            }
            motion.tick(player, form);
        }
        ALL.keySet().removeIf(id -> !(level.getEntity(id) instanceof Player player) || !forges(ModAttachments.form(player)));
    }

    /** Both suits with a nanoforge. That of a SculTech suit is built in. */
    private static boolean forges(FormState form) {
        return form.wears(FormType.SILT) || form.wears(FormType.SCULTECH);
    }

    private static float share(FormState form) {
        return (float) form.swarm() / FormState.WHOLE;
    }

    private void tick(Player player, FormState form) {
        thickBefore = thick;
        stirBefore = stir;
        thick += Math.clamp(share(form) - thick, -0.05F, 0.03F);
        if (hit < 100) hit++;
        if (player.hurtTime > 0 && player.hurtTime == player.hurtDuration - 1) hit = 0;
        double x = player.getX() - player.xo, y = player.getY() - player.yo, z = player.getZ() - player.zo;
        boolean moves = x * x + y * y + z * z > 1.0E-4 || Math.abs(Mth.wrapDegrees(player.getYHeadRot() - yaw)) + Math.abs(player.getXRot() - pitch) > 1F || player.isSwinging() || hit < 40 || form.scene().isPresent();
        yaw = player.getYHeadRot();
        pitch = player.getXRot();
        still = moves ? 0 : still + 1;
        forge(player, form);
        boolean calm = ModConfig.CLIENT.lessFlashing.getAsBoolean();
        stir += calm ? 0.08F : hit < 30 ? 0.9F : form.flight() == FlightMode.BOOST ? 0.8F : form.flight() != FlightMode.NONE ? 0.5F : still == 0 ? 0.3F : 0.18F;
    }

    /** What the Nano Multitool and the Nano Combat Kit make of the hand. Nobody is told: a swing and what they look at say it all. */
    private void forge(Player player, FormState form) {
        outBefore = out;
        shieldBefore = shield;
        if (struck < 100) struck++;
        boolean builtIn = form.wears(FormType.SCULTECH), works = builtIn || form.modules().contains(SuitModule.NANO_MULTITOOL), fights = builtIn || form.modules().contains(SuitModule.NANO_COMBAT);
        boolean can = (works || fights) && form.ready() && !form.dust() && form.vigor() > 0 && player.getMainHandItem().isEmpty() && !CutterBeam.on(player), up = can && fights && Shielding.on(player);
        shield += Math.clamp((up ? 1F : 0F) - shield, -0.2F, 0.3F);
        SiltTools.Tool wanted = can && !up ? strikes(player, works, fights) : null;
        if (wanted == null) idle++;
        else {
            if (wanted != tool) out = outBefore = Math.min(out, 0.3F); // it flows from one into the other
            tool = wanted;
            idle = 0;
        }
        boolean stays = can && !up && idle < KEEP;
        out += Math.clamp((stays ? 1F : 0F) - out, -0.12F, 0.3F);
    }

    /** What they need for the blow they are striking, or null. A door that is opened with an empty hand looks like a blow too, but needs nothing. */
    private static SiltTools.@Nullable Tool strikes(Player player, boolean works, boolean fights) {
        Minecraft minecraft = Minecraft.getInstance();
        boolean self = player == minecraft.player, free = minecraft.gui.screen() == null, sneaks = works && player.isShiftKeyDown();
        boolean hits = self ? free && minecraft.options.keyAttack.isDown() : player.isSwinging(), uses = sneaks && (self ? free && minecraft.options.keyUse.isDown() : player.isSwinging());
        if (!hits && !uses) return null;
        Aim.Line line = Aim.line(player, player.getViewVector(1F), player.blockInteractionRange(), 0.3);
        if (!line.met().isEmpty()) return sneaks && line.met().getFirst() instanceof IShearable ? SiltTools.Tool.SHEARS : fights && hits ? SiltTools.Tool.BLADE : null;
        if (line.side() == null) return fights && hits ? SiltTools.Tool.BLADE : null;
        BlockState state = player.level().getBlockState(line.side().getBlockPos());
        if (uses) { // what it made of the block says which one it was
            if (state.is(Blocks.FARMLAND)) return SiltTools.Tool.HOE;
            if (state.is(Blocks.DIRT_PATH)) return SiltTools.Tool.SHOVEL;
            if (state.is(Blocks.CARVED_PUMPKIN) || state.getBlock() instanceof BeehiveBlock) return SiltTools.Tool.SHEARS;
            if (!hits) return state.is(BlockTags.MINEABLE_WITH_AXE) ? SiltTools.Tool.AXE : null;
        }
        Multitool.Tool tool = works ? Multitool.of(player, state) : null;
        return tool == null ? null : switch (tool) {
            case PICKAXE -> SiltTools.Tool.PICK;
            case AXE -> SiltTools.Tool.AXE;
            case SHOVEL -> SiltTools.Tool.SHOVEL;
            case HOE -> SiltTools.Tool.HOE;
            case SHEARS -> SiltTools.Tool.SHEARS;
        };
    }

    public static void extract(Player player, AvatarRenderState state) {
        SiltMotion motion = ALL.get(player.getId());
        float partial = state.partialTick;
        Pose pose = motion == null ? new Pose(share(ModAttachments.form(player)), 0F, 100F, SiltTools.Tool.BLADE, 0F, 0F, 100F) : new Pose(Mth.lerp(partial, motion.thickBefore, motion.thick),
                Mth.lerp(partial, motion.stirBefore, motion.stir), motion.hit + partial,
                motion.tool, Mth.lerp(partial, motion.outBefore, motion.out), Mth.lerp(partial, motion.shieldBefore, motion.shield), motion.struck + partial);
        state.setRenderData(KEY, pose);
        Minecraft minecraft = Minecraft.getInstance();
        if (pose.shield <= 0F && pose.out <= 0F || player == minecraft.getCameraEntity() && minecraft.options.getCameraType().isFirstPerson()) return;
        // Held out like a shield, or like anything else in a hand.
        boolean right = state.mainArm == HumanoidArm.RIGHT;
        ArmPose now = right ? state.rightArmPose : state.leftArmPose, then = pose.shield > 0.3F ? ArmPose.BLOCK : now == ArmPose.EMPTY ? ArmPose.ITEM : now;
        if (right) state.rightArmPose = then;
        else state.leftArmPose = then;
    }
}
