package dev.scultech.client.gantry;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.scultech.client.render.rivet.ArmParts;
import dev.scultech.client.render.rivet.ArmRig;
import dev.scultech.client.render.rivet.ArmShape;
import dev.scultech.client.render.rivet.ArmShape.Part;
import dev.scultech.client.render.rivet.GantrySpace;
import dev.scultech.client.render.rivet.RivetMotion.Gripper;
import dev.scultech.client.render.rivet.WeldMotion;
import dev.scultech.form.SceneType;
import dev.scultech.gantry.GantryArmBlock;
import dev.scultech.gantry.GantryArmBlockEntity;
import dev.scultech.gantry.GantryPadBlock;
import dev.scultech.gantry.GantryPadBlockEntity;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;

/** One robot arm on its column. {@link ArmMind} says where the gripper is, {@link ArmRig} how the rest follows. */
final class GantryArmRenderer implements BlockEntityRenderer<GantryArmBlockEntity, GantryArmRenderer.State> {
    record Placed(Part part, Matrix4f matrix, float glow) {}

    record Cable(Vector3f from, Vector3f bend, Vector3f to, float thickness, int color) {}

    static final class State extends BlockEntityRenderState {
        final List<Placed> parts = new ArrayList<>();
        final List<Cable> cables = new ArrayList<>();
        @Nullable Matrix4f flame;
        float heat;
    }

    private final Map<GantryArmBlockEntity, ArmMind> minds = new WeakHashMap<>();

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(GantryArmBlockEntity arm, State state, float partialTicks, Vec3 cameraPosition, ModelFeatureRenderer.@Nullable CrumblingOverlay breakProgress) {
        BlockEntityRenderer.super.extractRenderState(arm, state, partialTicks, cameraPosition, breakProgress);
        state.parts.clear();
        state.cables.clear();
        state.flame = null;
        Level level = arm.getLevel();
        if (level == null) return;
        BlockPos pos = arm.getBlockPos();
        state.lightCoords = LightCoordsUtil.max(state.lightCoords, LightCoordsUtil.getLightCoords(level, pos.above(3)));

        BlockPos padPos = GantryArmBlock.padOf(level, pos, arm.getBlockState());
        GantryPadBlockEntity pad = padPos != null && level.getBlockEntity(padPos) instanceof GantryPadBlockEntity found ? found : null;
        // An arm without a pad behaves like a left one.
        Direction inwards = arm.getBlockState().getValue(GantryArmBlock.FACING), front = inwards.getCounterClockWise();
        boolean left = true;
        if (pad != null) {
            front = pad.getBlockState().getValue(GantryPadBlock.FACING);
            left = GantryPadBlock.armPos(padPos, pad.getBlockState(), true).equals(pos);
            inwards = left ? front.getClockWise() : front.getCounterClockWise();
        }
        float yaw = front.toYRot();
        Vec3 origin = Vec3.atBottomCenterOf(pos); // of everything drawn here
        Vector3f anchor = new Vector3f(inwards.getStepX() * GantryPadBlock.REACH, (float) GantryPadBlock.HEIGHT, inwards.getStepZ() * GantryPadBlock.REACH);
        Matrix4f toWorld = new Matrix4f().translation(anchor).mul(GantrySpace.matrix(yaw));

        GantryStage stage = GantryStage.of(pad, partialTicks);
        double now = level.getGameTime() + (double) partialTicks;
        Gripper gripper = minds.computeIfAbsent(arm, a -> new ArmMind()).update(stage, left, now, level.players(), origin, toWorld);

        Vector3f target = toWorld.transformPosition(new Vector3f(gripper.position()));
        Quaternionf rotation = GantrySpace.turn(yaw).mul(gripper.rotation());
        Vector3f shoulder = new Vector3f(0F, ArmShape.SHOULDER, 0F);
        // Up, to the front and a little outwards, so that nothing of it hides behind the column. No place the gripper has to reach lies exactly the other way, so the elbow never flips.
        Vector3f elbowWay = new Vector3f(-0.25F * inwards.getStepX() + 0.6F * front.getStepX(), 1F, -0.25F * inwards.getStepZ() + 0.6F * front.getStepZ());
        ArmRig rig = ArmRig.reach(shoulder, target, rotation, elbowWay);

        float lamp = stage.scene() != null || stage.welding() ? 1F : pad == null ? 0F : 0.55F + 0.1F * (float) Math.sin(now * 0.07);
        put(state, Part.TURRET, rig.turret(), 0F);
        put(state, Part.UPPER, rig.upper(), 0F);
        put(state, Part.FORE, rig.fore(), lamp);
        put(state, Part.HAND, rig.hand(), lamp);
        float spread = (gripper.grasp() * 0.9375F + gripper.open() * 2F) / 16F;
        put(state, Part.JAW, new Matrix4f(rig.hand()).translate(spread, 0F, 0F), 0F);
        put(state, Part.JAW, new Matrix4f(rig.hand()).rotateY((float) Math.PI).translate(spread, 0F, 0F), 0F);
        put(state, Part.NOZZLE, new Matrix4f(rig.hand()).translate(0F, (gripper.tool() - 1F) * 3F / 16F, 0F), 0F);

        // The piston sits between the bones, on the inner side of the elbow.
        Vector3f above = rig.upper().transformPosition(new Vector3f(0F, -14F / 16F, 0F)), below = rig.fore().transformPosition(new Vector3f(0F, 11F / 16F, 0F));
        Vector3f inner = new Vector3f(shoulder).add(rig.wrist()).mul(0.5F).sub(rig.elbow()).normalize(3F / 16F);
        above.add(inner);
        below.add(inner);
        put(state, Part.PISTON_BARREL, ArmRig.towards(above, below), 0F);
        put(state, Part.PISTON_ROD, ArmRig.towards(below, above), 0F);

        Vector3f outer = new Vector3f(inner).mul(-0.9F);
        Vector3f socket = new Vector3f(-0.36F * inwards.getStepX(), 1.9F, -0.36F * inwards.getStepZ());
        Vector3f shoulderBack = rig.upper().transformPosition(new Vector3f(0F, -9F / 16F, 0F)).add(outer);
        Vector3f sag = new Vector3f(socket).lerp(shoulderBack, 0.5F).add(-0.45F * inwards.getStepX(), -0.25F, -0.45F * inwards.getStepZ());
        state.cables.add(new Cable(socket, sag, shoulderBack, 0.045F, 0xFF1C2026));
        Vector3f on = rig.fore().transformPosition(new Vector3f(0F, 9F / 16F, 0F)).add(outer);
        Vector3f loop = new Vector3f(rig.elbow()).sub(new Vector3f(inner).normalize(0.55F));
        state.cables.add(new Cable(shoulderBack, loop, on, 0.035F, 0xFF8F4A2C));

        boolean riveting = stage.scene() == SceneType.RIVET_DRESS && !left && stage.frame() > 88F && stage.frame() < 96F && stage.frame() % 1F < 0.45F;
        boolean burning = stage.welding() && gripper.tool() > 0.95F && WeldMotion.spark(stage.look(), stage.section(), stage.weldFrame()) != null;
        if (riveting || burning) {
            float flicker = 1F + 0.45F * (float) Math.sin(now * 5.1) * (float) Math.sin(now * 3.3);
            state.flame = new Matrix4f(rig.hand()).translate(0F, 6.4F / 16F, 0F).rotateXYZ((float) now * 2F, (float) now * 3F, 0F).scale(flicker);
            state.heat = dev.scultech.ModConfig.CLIENT.lessFlashing.getAsBoolean() ? 0.5F : 1F;
        }
    }

    private static void put(State state, Part part, Matrix4f matrix, float glow) {
        state.parts.add(new Placed(part, matrix, glow));
    }

    @Override
    public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        poseStack.pushPose();
        poseStack.translate(0.5F, 0F, 0.5F);
        for (Placed placed : state.parts) ArmParts.submit(poseStack, collector, placed.part, placed.matrix, state.lightCoords, placed.glow);
        if (state.flame != null) {
            poseStack.pushPose();
            poseStack.mulPose(state.flame);
            ArmParts.glow(poseStack, collector, Part.FLAME, state.heat);
            poseStack.scale(1.7F, 1.7F, 1.7F);
            ArmParts.glow(poseStack, collector, Part.FLAME, state.heat * 0.4F);
            poseStack.popPose();
        }
        int light = state.lightCoords;
        List<Cable> cables = List.copyOf(state.cables);
        collector.submitCustomGeometry(poseStack, RenderTypes.entityCutout(ArmParts.TEXTURE), (pose, buffer) -> {
            for (Cable cable : cables) cable(pose, buffer, cable, light);
        });
        poseStack.popPose();
    }

    /** A square tube along a curve. */
    private static void cable(PoseStack.Pose pose, VertexConsumer buffer, Cable cable, int light) {
        int steps = 9;
        Vector3f[][] rings = new Vector3f[steps + 1][];
        for (int i = 0; i <= steps; i++) {
            float t = (float) i / steps, s = 1F - t;
            Vector3f at = new Vector3f(cable.from).mul(s * s).add(new Vector3f(cable.bend).mul(2F * s * t)).add(new Vector3f(cable.to).mul(t * t));
            Vector3f along = new Vector3f(cable.bend).sub(cable.from).mul(s).add(new Vector3f(cable.to).sub(cable.bend).mul(t)).normalize();
            Vector3f a = new Vector3f(along).cross(0.31F, 0.13F, 0.94F).normalize(cable.thickness), b = new Vector3f(along).cross(a).normalize(cable.thickness);
            rings[i] = new Vector3f[] {new Vector3f(at).add(a), new Vector3f(at).add(b), new Vector3f(at).sub(a), new Vector3f(at).sub(b)};
        }
        for (int i = 0; i < steps; i++) {
            Vector3f middle = new Vector3f(rings[i][0]).add(rings[i][2]).mul(0.5F);
            for (int k = 0; k < 4; k++) {
                int n = (k + 1) % 4;
                Vector3f normal = new Vector3f(rings[i][k]).add(rings[i][n]).mul(0.5F).sub(middle).normalize();
                for (Vector3f v : new Vector3f[] {rings[i][k], rings[i][n], rings[i + 1][n], rings[i + 1][k]}) {
                    // The last pixel of the texture is plain white, see tools/ArtMaker.java.
                    buffer.addVertex(pose, v).setColor(cable.color).setUv(0.999F, 0.999F).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light)
                            .setNormal(pose, normal);
                }
            }
        }
    }

    @Override
    public AABB getRenderBoundingBox(GantryArmBlockEntity arm) {
        return new AABB(arm.getBlockPos()).inflate(2.5, 0, 2.5).expandTowards(0, 4, 0);
    }

    @Override
    public boolean shouldRenderOffScreen() {
        return true;
    }
}
