package dev.scultech.client.machine;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import dev.scultech.SculTech;
import dev.scultech.client.cradle.Boxes;
import dev.scultech.form.Genome;
import dev.scultech.machine.IchorGeodeBlockEntity;
import dev.scultech.machine.WorkBlockEntity;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** The ichor in the basin and the crystals that grow out of it, in the colour of what they will be. */
final class IchorGeodeRenderer extends MachineRenderer<IchorGeodeBlockEntity, IchorGeodeRenderer.State> {
    private static final Identifier CRYSTAL = SculTech.id("textures/entity/geode_crystal.png"), ICHOR = SculTech.id("textures/entity/culture_ichor.png"),
            BUBBLE = SculTech.id("textures/entity/culture_bubble.png");
    private static final int SIDES = 6;
    private static final float SEED = 0.05F;
    /** x, y, z of the root in pixels, where it leans to and how far in degrees, thickness, length, when it starts to grow. */
    private static final float[][] SHARDS = {
            {8, 5.4F, 8, 0, 3, 1.55F, 9.6F, 0}, {6.7F, 5, 7.2F, 235, 24, 0.95F, 6.2F, 0.08F}, {9.4F, 5, 7.4F, 115, 27, 1, 5.6F, 0.16F}, {8.3F, 5, 9.4F, 20, 22, 0.95F, 6.8F, 0.24F},
            {7.6F, 4.2F, 5.6F, 175, 34, 0.8F, 4.4F, 0.32F}, {5.6F, 4, 9.2F, 290, 38, 0.75F, 4.4F, 0.4F}, {10.6F, 4, 9.3F, 65, 36, 0.8F, 4.6F, 0.46F}, {10.2F, 4, 5.6F, 140, 30, 0.6F, 3.2F, 0.52F}};

    static final class State extends MachineRenderer.State {
        float grown, ichor, time;
        boolean working;
        int colour;
    }

    private final ItemModelResolver items;
    private final Map<Item, Integer> colours = new HashMap<>();

    IchorGeodeRenderer(BlockEntityRendererProvider.Context context) {
        items = context.itemModelResolver();
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(IchorGeodeBlockEntity geode, State state, float partialTicks, Vec3 camera, ModelFeatureRenderer.@Nullable CrumblingOverlay breaking) {
        super.extractRenderState(geode, state, partialTicks, camera, breaking);
        state.working = geode.status() == WorkBlockEntity.Status.WORKING;
        state.grown = geode.result().isEmpty() ? 0 : Math.max(SEED, geode.done(partialTicks)); // one sees at once that there is a gem
        state.colour = state.grown == 0 ? -1 : colours.computeIfAbsent(geode.result().getItem(), item -> colour(geode.result(), geode.getLevel()));
        state.ichor = (float) geode.ichor.amount() / IchorGeodeBlockEntity.CAPACITY;
        state.time = geode.getLevel() == null ? 0 : geode.getLevel().getGameTime() % 24_000 + partialTicks;
    }

    /** The middle of the item's picture, so that whatever a data pack grows looks like itself. Strong pixels count more, and it is never too dark for a crystal. */
    private int colour(ItemStack stack, @Nullable Level level) {
        ItemStackRenderState item = new ItemStackRenderState();
        items.updateForTopItem(item, stack, ItemDisplayContext.FIXED, level, null, 0);
        var material = item.pickParticleMaterial(RandomSource.create(0));
        if (material == null) return -1;
        var image = material.sprite().contents().getOriginalImage();
        float[] sum = new float[3];
        for (int y = 0; y < image.getHeight(); y++) for (int x = 0; x < image.getWidth(); x++) {
            int pixel = image.getPixel(x, y);
            if (ARGB.alpha(pixel) < 128) continue;
            float r = ARGB.redFloat(pixel), g = ARGB.greenFloat(pixel), b = ARGB.blueFloat(pixel), high = Math.max(r, Math.max(g, b));
            float weight = 0.01F + high * high * high * (0.3F + high - Math.min(r, Math.min(g, b)));
            sum[0] += r * weight;
            sum[1] += g * weight;
            sum[2] += b * weight;
        }
        float most = Math.max(sum[0], Math.max(sum[1], sum[2]));
        return most == 0 ? -1 : ARGB.colorFromFloat(1, sum[0] / most, sum[1] / most, sum[2] / most);
    }

    @Override
    void submitParts(State state, PoseStack pose, SubmitNodeCollector collector) {
        int light = state.lightCoords, glow = LightCoordsUtil.max(light, LightCoordsUtil.pack(state.working ? 12 : 7, 0));
        if (state.ichor > 0) {
            float top = Mth.lerp(state.ichor, 3.3F, 4.9F) + (state.working ? Mth.sin(state.time * 0.08F) * 0.08F : 0), slide = state.time * 0.03F % 16;
            collector.submitCustomGeometry(pose, RenderTypes.entityTranslucent(ICHOR), (at, out) ->
                    Boxes.quad(at, out, 3, top, 13, 13, top, 13, 13, top, 3, 3, top, 3, slide, slide, 10, 10, 0, 1, 0, 0xFF000000 | Genome.DEFAULT_COLOUR, glow));
            if (state.working) collector.submitCustomGeometry(pose, RenderTypes.entityTranslucentEmissive(BUBBLE), (at, out) -> bubbles(state.time, top, at, out));
        }
        if (state.grown <= 0) return;
        for (float[] s : SHARDS) {
            float grown = Math.clamp((state.grown - s[7]) / (1 - s[7]), 0F, 1F);
            if (grown <= 0) continue;
            pose.pushPose();
            pose.translate(s[0] / 16, s[1] / 16, s[2] / 16);
            pose.rotateDegrees(Axis.YP, s[3]);
            pose.rotateDegrees(Axis.XP, s[4]);
            float wide = s[5] * Mth.sqrt(grown), length = s[6] * (float) Math.pow(grown, 0.75);
            collector.submitCustomGeometry(pose, RenderTypes.entityCutout(CRYSTAL), (at, out) -> shard(at, out, wide, length, state.colour, glow));
            pose.popPose();
        }
    }

    /** Six sides and a point. */
    private static void shard(PoseStack.Pose pose, VertexConsumer out, float r, float length, int colour, int light) {
        float shoulder = Math.max(length - r * 1.7F, length * 0.4F);
        for (int i = 0; i < SIDES; i++) {
            float a = i * Mth.TWO_PI / SIDES, b = a + Mth.TWO_PI / SIDES, middle = (a + b) / 2;
            float ax = Mth.sin(a) * r, az = Mth.cos(a) * r, bx = Mth.sin(b) * r, bz = Mth.cos(b) * r, nx = Mth.sin(middle), nz = Mth.cos(middle);
            // Every side a little different, or it looks like a tube from afar.
            int tone = ARGB.scaleRGB(colour, i % 2 == 0 ? 1F : 0.82F), tip = ARGB.srgbLerp(i % 2 == 0 ? 0.45F : 0.2F, colour, -1);
            Boxes.quad(pose, out, ax, -1, az, bx, -1, bz, bx * 0.94F, shoulder, bz * 0.94F, ax * 0.94F, shoulder, az * 0.94F, i * 3, 0, r, shoulder + 1, nx, 0, nz, tone, light);
            Boxes.quad(pose, out, ax * 0.94F, shoulder, az * 0.94F, bx * 0.94F, shoulder, bz * 0.94F, 0, length, 0, 0, length, 0, i * 3, 0, r, length - shoulder, nx * 0.8F, 0.6F, nz * 0.8F, tip, light);
        }
    }

    private static void bubbles(float time, float top, PoseStack.Pose pose, VertexConsumer out) {
        for (int i = 0; i < 5; i++) {
            float t = (time + i * 17) / (34 + i * 5), angle = i * 2.1F + (int) t * 1.7F, x = 8 + Mth.cos(angle) * 4.2F, z = 8 + Mth.sin(angle) * 4.2F;
            float size = 0.45F * Mth.sin((t - (int) t) * Mth.PI);
            Boxes.box(pose, out, x - size, top - size * 0.4F, z - size, x + size, top + size, z + size, 0, 0, ARGB.color(200, 0xBFF8FC), LightCoordsUtil.FULL_BRIGHT);
        }
    }
}
