package dev.scultech.client.cradle;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;

import dev.scultech.SculTech;
import dev.scultech.cradle.CradleBlockEntity;
import dev.scultech.cradle.CultureMood;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.jspecify.annotations.Nullable;

/** What moves in a cradle: ichor, bubbles, glowing veins on the bone, and the culture. */
public final class CradleRenderer implements BlockEntityRenderer<CradleBlockEntity, CradleRenderer.State> {
    private static final Identifier ICHOR = SculTech.id("textures/entity/culture_ichor.png");
    private static final Identifier VEINS = SculTech.id("textures/entity/culture_veins.png");
    private static final Identifier BUBBLE = SculTech.id("textures/entity/culture_bubble.png");

    /** Lowest and highest surface of the ichor, and the middle of the glass, in pixels above the ground. */
    private static final float LOW = 4.1F, HIGH = 15.4F, MIDDLE = 22.5F;

    /** A snapshot of one frame. */
    record Frame(float ichor, CultureBlob.Look look, float bodyYaw, float life, boolean acting, float rattle, int light) {}

    public static final class State extends BlockEntityRenderState {
        @Nullable Frame frame;
    }

    public CradleRenderer(BlockEntityRendererProvider.Context context) {}

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(CradleBlockEntity cradle, State state, float partial, Vec3 camera, ModelFeatureRenderer.@Nullable CrumblingOverlay breaking) {
        BlockEntityRenderer.super.extractRenderState(cradle, state, partial, camera, breaking);
        if (cradle.getLevel() == null) return;
        int light = LightCoordsUtil.max(state.lightCoords, LightCoordsUtil.getLightCoords(cradle.getLevel(), cradle.getBlockPos().above()));
        state.lightCoords = light;
        CultureMood m = cradle.mood;
        float time = cradle.getLevel().getGameTime() % 24_000 + partial;
        float yaw = Mth.rotLerp(partial, m.yawO, m.yaw), press = Mth.lerp(partial, m.pressO, m.press), away = Mth.lerp(partial, m.awayO, m.away);
        // Flat on a pane, not in a corner.
        float body = Mth.rotLerp(press, yaw, Math.round(yaw / 90F) * 90F) + 180F * away;
        float aside = Mth.wrapDegrees(yaw - body) * Mth.DEG_TO_RAD;
        float flinch = Mth.lerp(partial, m.flinchO, m.flinch), pulse = Mth.lerp(partial, m.pulseO, m.pulse), size = Mth.lerp(partial, m.sizeO, m.size);
        CultureBlob.Look look = new CultureBlob.Look(size, press, flinch, away > 0.5F ? 0F : -Mth.sin(aside), Mth.lerp(partial, m.pitchO, m.pitch), pulse, time,
                (int) Math.floorMod(cradle.getBlockPos().asLong(), 50L), m.colour);
        state.frame = new Frame(Mth.lerp(partial, m.ichorO, m.ichor), look, body, size, m.acting, Mth.lerp(partial, m.rattleO, m.rattle), light);
    }

    @Override
    public void submit(State state, PoseStack stack, SubmitNodeCollector collector, CameraRenderState camera) {
        Frame f = state.frame;
        if (f == null) return;
        stack.pushPose();
        stack.translate(0.5F, 0F, 0.5F);
        if (f.rattle > 0.01F) {
            float t = f.look.time();
            stack.translate(Mth.sin(t * 4.1F) * 0.02F * f.rattle, 0F, Mth.cos(t * 5.3F) * 0.02F * f.rattle);
        }
        stack.pushPose();
        stack.translate(0F, (MIDDLE + Mth.sin(f.look.time() * 0.045F) * 0.4F * (1F - f.look.press())) / 16F, 0F);
        stack.mulPose(new Matrix4f().rotationY(-f.bodyYaw * Mth.DEG_TO_RAD));
        if (!f.acting) CultureBlob.submit(f.look, stack, collector, f.light);
        stack.popPose();
        collector.submitCustomGeometry(stack, RenderTypes.entityTranslucentEmissive(VEINS), (pose, out) -> veins(f, pose, out));
        if (f.ichor > 0.001F) collector.submitCustomGeometry(stack, RenderTypes.entityTranslucent(ICHOR), (pose, out) -> ichor(f, pose, out));
        collector.submitCustomGeometry(stack, RenderTypes.entityTranslucentEmissive(BUBBLE), (pose, out) -> bubbles(f, pose, out));
        stack.popPose();
    }

    private static float surface(Frame f) {
        return Mth.lerp(f.ichor, LOW, HIGH);
    }

    /** Glows by itself, but not at full strength. */
    private static int glowing(int light) {
        return LightCoordsUtil.max(light, LightCoordsUtil.pack(11, 0));
    }

    private static void ichor(Frame f, PoseStack.Pose pose, VertexConsumer out) {
        float t = f.look.time(), top = surface(f) + Mth.sin(t * 0.08F) * 0.12F;
        int deep = ARGB.color(235, ARGB.srgbLerp(0.55F, f.look.colour() | 0xFF000000, 0xFF05161B));
        int bright = ARGB.color(245, ARGB.srgbLerp(0.18F, f.look.colour() | 0xFF000000, 0xFF0B2A33));
        int light = glowing(f.light);
        float slide = t * 0.03F % 16F;
        Boxes.sides(pose, out, -4.95F, LOW, -4.95F, 4.95F, top, 4.95F, slide, slide * 0.5F, deep, light);
        Boxes.quad(pose, out, -4.95F, top, 4.95F, 4.95F, top, 4.95F, 4.95F, top, -4.95F, -4.95F, top, -4.95F, 3 - slide, slide, 9.9F, 9.9F, 0, 1, 0, bright, light);
    }

    /** From the basin up through the glass, each on its own path. More of them with a bigger culture. */
    private static void bubbles(Frame f, PoseStack.Pose pose, VertexConsumer out) {
        if (f.ichor < 0.01F) return;
        int count = f.life > 0F ? 5 + Math.round(f.life * 5F) : 3;
        float ceiling = f.life > 0F ? 28.2F : surface(f);
        for (int i = 0; i < count; i++) {
            float lifetime = 70F + i * 13F % 50F;
            float t = (f.look.time() + i * 41F) / lifetime;
            int round = (int) t;
            t -= round;
            float angle = i * 2.1F + round * 1.7F, away = 3.9F + Mth.sin(round * 2.3F + i) * 0.5F;
            float size = (0.28F + i % 3 * 0.12F) * Math.min(1F, t * 6F);
            float y = Mth.lerp(t * t * 0.4F + t * 0.6F, LOW + 0.5F, ceiling);
            float x = Mth.cos(angle) * away + Mth.sin(t * 19F + i) * 0.35F, z = Mth.sin(angle) * away + Mth.cos(t * 17F + i) * 0.35F;
            int colour = ARGB.color((int) (210 * Math.min(1F, (1F - t) * 8F)), ARGB.srgbLerp(0.5F, f.look.colour() | 0xFF000000, -1));
            Boxes.box(pose, out, x - size, y - size, z - size, x + size, y + size, z + size, 0, 0, colour, LightCoordsUtil.FULL_BRIGHT);
        }
    }

    /** The bone shines through where something lives in the glass. */
    private static void veins(Frame f, PoseStack.Pose pose, VertexConsumer out) {
        if (f.life <= 0F) return;
        float beat = f.look.time() % 44F, glow = 0.45F + 0.25F * (beat < 6F ? Mth.sin(beat / 6F * Mth.PI) : 0F) + 0.5F * f.look.pulse();
        int colour = ARGB.color(Math.min(1F, glow * (0.35F + 0.65F * f.life)), f.look.colour());
        for (int turn = 0; turn < 4; turn++) {
            pose.pose().rotateY(Mth.HALF_PI);
            pose.normal().rotateY(Mth.HALF_PI);
            Boxes.quad(pose, out, -8F, 13F, 8.02F, 8F, 13F, 8.02F, 8F, 16F, 8.02F, -8F, 16F, 8.02F, 0, 0, 16, 3, 0, 0, 1, colour, LightCoordsUtil.FULL_BRIGHT);
            for (int side = -1; side <= 1; side += 2) {
                float x = side * 5.75F;
                Boxes.quad(pose, out, x - 1F, 5F, 6.77F, x + 1F, 5F, 6.77F, x + 1F, 13F, 6.77F, x - 1F, 13F, 6.77F, turn * 4 + side + 1, 8, 2, 8, 0, 0, 1, colour,
                        LightCoordsUtil.FULL_BRIGHT);
                Boxes.quad(pose, out, x - 0.8F, 18F, 6.77F, x + 0.8F, 18F, 6.77F, x + 0.8F, 28F, 6.77F, x - 0.8F, 28F, 6.77F, turn * 4 + side + 5, 4, 2, 10, 0, 0, 1,
                        colour, LightCoordsUtil.FULL_BRIGHT);
            }
        }
    }

    @Override
    public AABB getRenderBoundingBox(CradleBlockEntity cradle) {
        return new AABB(cradle.getBlockPos()).expandTowards(0, 1, 0);
    }
}
