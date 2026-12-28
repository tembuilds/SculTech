package dev.scultech.client.machine;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import dev.scultech.ModConfig;
import dev.scultech.SculTech;
import dev.scultech.client.cradle.Boxes;
import dev.scultech.form.Genome;
import dev.scultech.logistics.Nodes;
import dev.scultech.machine.Harvester;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.ARGB;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.util.context.ContextKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.entity.SpawnerBlockEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.ExtractLevelRenderStateEvent;
import net.neoforged.neoforge.client.event.SubmitCustomGeometryEvent;
import net.neoforged.neoforge.common.NeoForge;

/**
 * Sculk around the cage of a spawner, like a mouth that holds it: the middle of every side stays open, so one sees the creature. Drawn beside the
 * vanilla spawner, as nodes are. The spawners report themselves while they tick, see {@link Harvester#SEEN}.
 */
final class HarvesterClient {
    private static final int RANGE = 64, DETAIL = 28;
    private static final RenderType SKIN = RenderTypes.entityCutout(SculTech.id("textures/entity/node/skin.png")), WHITE = RenderTypes.entityCutout(SculTech.id("textures/entity/node/bulb.png")),
            SHELL = RenderTypes.entityTranslucent(SculTech.id("textures/entity/node/bulb.png")), GROWTH = RenderTypes.entityCutout(SculTech.id("textures/entity/harvester/growth.png")),
            VEINS = RenderTypes.entityTranslucentEmissive(SculTech.id("textures/entity/harvester/veins.png"));
    private static final int BONE = 0xFFC9BFA3, ICHOR = 0xFF000000 | Genome.DEFAULT_COLOUR;
    /** The pulse runs up the cage in this many steps, each so many ticks after the one below. */
    private static final int STRIPS = 4;
    private static final float DELAY = 3.5F;
    /** Heights of what lies flat on top, at least a quarter of a pixel apart, or they flicker. The spawner itself ends at 16, the bulb stands on the plate. */
    private static final float ARM_TOP = 15.4F, BAND_TOP = 15.7F, LID = 16.3F, VEIN = 16.6F, PLATE = 17F, ICHOR_LOW = 17.3F, ICHOR_HIGH = 21.35F;
    /** Heights and half widths of the four arms at the corners. */
    private static final float[] ARM_Y = {0.04F, 3.5F, 7, 10.5F, 14, 17.2F}, ARM_R = {2.2F, 1.75F, 1.5F, 1.35F, 1.6F}, ARM_SHIFT = {0.2F, 0, 0.25F, 0.05F, -0.1F};

    private record Near(SpawnerBlockEntity spawner, Harvester harvester, boolean open, int light, AABB box) {}
    /** @param beat ticks since the last beat, or far too many while it rests */
    private record Placed(Near near, float fill, float beat) {}
    private record Drawn(List<Placed> all) {}
    private record Pose(PoseStack.Pose middle, PoseStack.Pose[] sides, Placed at, boolean detailed) {}

    private static final ContextKey<Drawn> KEY = new ContextKey<>(SculTech.id("spawner_harvesters"));
    private static List<Near> near = List.of();

    static void register() {
        NeoForge.EVENT_BUS.addListener(HarvesterClient::tick);
        NeoForge.EVENT_BUS.addListener(HarvesterClient::extract);
        NeoForge.EVENT_BUS.addListener(HarvesterClient::submit);
    }

    private static void tick(ClientTickEvent.Post event) {
        ClientLevel level = Minecraft.getInstance().level;
        Entity camera = Minecraft.getInstance().getCameraEntity();
        Harvester.SEEN.removeIf(spawner -> spawner.isRemoved() || spawner.getLevel() != level || Harvester.on(spawner) == null);
        if (level == null || camera == null || Harvester.SEEN.isEmpty()) {
            near = List.of();
            return;
        }
        List<Near> found = new ArrayList<>();
        for (SpawnerBlockEntity spawner : Harvester.SEEN) {
            BlockPos pos = spawner.getBlockPos();
            if (!pos.closerToCenterThan(camera.position(), RANGE)) continue;
            boolean open = level.getBlockState(pos.above()).isAir() && Nodes.at(level, pos, Direction.UP) == null;
            found.add(new Near(spawner, Harvester.on(spawner), open, LightCoordsUtil.getLightCoords(level, pos), new AABB(pos).inflate(0.4)));
        }
        near = found;
    }

    private static void extract(ExtractLevelRenderStateEvent event) {
        if (near.isEmpty()) return;
        float partial = event.getDeltaTracker().getGameTimeDeltaPartialTick(false);
        List<Placed> seen = new ArrayList<>();
        for (Near one : near) {
            if (!event.getFrustum().isVisible(one.box)) continue;
            float beat = one.harvester.working() ? Math.floorMod(event.getLevel().getGameTime() + Harvester.phase(one.spawner.getBlockPos()), (long) Harvester.BEAT) + partial : 1_000;
            seen.add(new Placed(one, one.harvester.fill(partial), beat));
        }
        if (!seen.isEmpty()) event.getRenderState().setRenderData(KEY, new Drawn(seen));
    }

    /** How strong the beat is, so many ticks after it began. */
    private static float pulse(float ticks) {
        float strong = ticks < 0 ? 0 : ticks < 3 ? ticks / 3 : (float) Math.exp((3 - ticks) / 8);
        return ModConfig.CLIENT.lessFlashing.get() ? strong * 0.4F : strong;
    }

    private static void submit(SubmitCustomGeometryEvent event) {
        Drawn drawn = event.getLevelRenderState().getRenderData(KEY);
        if (drawn == null) return;
        Vec3 camera = event.getLevelRenderState().cameraRenderState.pos;
        PoseStack stack = event.getPoseStack();
        List<Pose> all = new ArrayList<>();
        for (Placed one : drawn.all) {
            Vec3 at = Vec3.atLowerCornerOf(one.near.spawner.getBlockPos());
            stack.pushPose();
            stack.translate(at.subtract(camera));
            PoseStack.Pose middle = stack.last().copy();
            PoseStack.Pose[] sides = new PoseStack.Pose[4];
            for (int i = 0; i < 4; i++) {
                stack.pushPose();
                stack.translate(0.5F, 0, 0.5F);
                stack.rotateDegrees(Axis.YP, i * 90);
                stack.translate(-0.5F, 0, -0.5F);
                sides[i] = stack.last().copy();
                stack.popPose();
            }
            all.add(new Pose(middle, sides, one, at.closerThan(camera, DETAIL)));
            stack.popPose();
        }
        SubmitNodeCollector collector = event.getSubmitNodeCollector();
        collector.submitCustomGeometry(stack, GROWTH, (pose, out) -> all.forEach(one -> growth(one, out)));
        collector.submitCustomGeometry(stack, SKIN, (pose, out) -> all.forEach(one -> skin(one, out)));
        collector.submitCustomGeometry(stack, WHITE, (pose, out) -> all.forEach(one -> hard(one, out)));
        collector.submitCustomGeometry(stack, VEINS, (pose, out) -> all.forEach(one -> veins(one, out)));
        collector.submitCustomGeometry(stack, SHELL, (pose, out) -> all.forEach(one -> shell(one, out)));
    }

    // ---- the shape. Pixels from the lower corner of the block. Everything four times, each time a quarter turned; seen here from the side of +z.

    private static void growth(Pose one, VertexConsumer out) {
        int light = one.at.near.light;
        for (PoseStack.Pose side : one.sides) face(side, out, LID, 0, 16, -1, light);
        lid(one.middle, out, LID, -1, light);
        Boxes.quad(one.middle, out, 0, -0.3F, 0, 16, -0.3F, 0, 16, -0.3F, 16, 0, -0.3F, 16, 0, 0, 16, 16, 0, -1, 0, -1, light);
    }

    private static void face(PoseStack.Pose pose, VertexConsumer out, float z, float y0, float y1, int colour, int light) {
        Boxes.quad(pose, out, 0, y0, z, 16, y0, z, 16, y1, z, 0, y1, z, 0, 16 - y1, 16, y1 - y0, 0, 0, 1, colour, light);
    }

    private static void lid(PoseStack.Pose pose, VertexConsumer out, float y, int colour, int light) {
        Boxes.quad(pose, out, 0, y, 16, 16, y, 16, 16, y, 0, 0, y, 0, 0, 0, 16, 16, 0, 1, 0, colour, light);
    }

    private static void veins(Pose one, VertexConsumer out) {
        float high = 16F / STRIPS;
        for (int strip = 0; strip <= STRIPS; strip++) {
            int colour = ARGB.color((one.at.near.harvester.working() ? 0.22F : 0.08F) + 0.75F * pulse(one.at.beat - strip * DELAY), ICHOR);
            if (strip == STRIPS) lid(one.middle, out, VEIN, colour, LightCoordsUtil.FULL_BRIGHT);
            else for (PoseStack.Pose side : one.sides) face(side, out, VEIN, strip * high, (strip + 1) * high, colour, LightCoordsUtil.FULL_BRIGHT);
        }
    }

    private static void skin(Pose one, VertexConsumer out) {
        int light = one.at.near.light;
        boolean open = one.at.near.open;
        for (int i = 0; i < 4; i++) {
            PoseStack.Pose side = one.sides[i];
            int u = i * 3;
            Boxes.box(side, out, 1.5F, 0.05F, 14.2F, 14.5F, 2.2F, 16.9F, u, 0, -1, light);
            // The arm at the corner swells where the pulse is.
            for (int part = 0; part < ARM_R.length; part++) {
                float r = ARM_R[part] + 0.3F * pulse(one.at.beat - part * DELAY * 0.8F), at = 15.7F + ARM_SHIFT[(part + i) % ARM_SHIFT.length];
                float top = part == ARM_R.length - 1 && !open ? ARM_TOP : ARM_Y[part + 1];
                Boxes.box(side, out, at - r, ARM_Y[part], at - r, at + r, top, at + r, u + part * 2, part * 3, -1, light);
            }
            Boxes.box(side, out, 1.6F, 14.5F, 14.6F, 14.4F, open ? 16.9F : BAND_TOP, 16.85F, u, 6, -1, light);
            if (open) { // to the bulb on top
                Boxes.box(side, out, 12.3F, 16.4F, 12.3F, 15, 18.4F, 15, u, 2, -1, light);
                Boxes.box(side, out, 10.2F, 16.5F, 10.2F, 12.7F, 18.9F, 12.7F, u, 8, -1, light);
            }
            if (!one.detailed) continue;
            Boxes.box(side, out, 3.8F + i * 0.5F, 0.06F, 15.6F, 8.4F + i * 0.5F, 1.25F, 18.1F, u, 4, -1, light);
            Boxes.box(side, out, 10.6F, 0.07F, 15.7F, 13.2F, 0.95F, 17.7F, u, 9, -1, light);
            Boxes.box(side, out, 16.2F, 0.06F, 16.2F, 18.7F, 1.1F, 18.7F, u, 12, -1, light);
        }
        if (open) Boxes.box(one.middle, out, 4.9F, 16.45F, 4.9F, 11.1F, PLATE, 11.1F, 0, 0, -1, light);
    }

    /** Teeth, claws, the blisters at the arms and the ichor in the bulb. */
    private static void hard(Pose one, VertexConsumer out) {
        int light = one.at.near.light;
        float fill = one.at.fill, strong = pulse(one.at.beat - STRIPS * DELAY), r = 0.95F + 0.15F * pulse(one.at.beat - 2 * DELAY);
        // Dark while empty.
        int blister = ARGB.scaleRGB(ICHOR, Math.min(1, 0.25F + 0.55F * fill + 0.35F * pulse(one.at.beat - 2 * DELAY)));
        int blisterLight = fill > 0 || one.at.near.harvester.working() ? LightCoordsUtil.FULL_BRIGHT : light;
        for (int i = 0; i < 4; i++) {
            PoseStack.Pose side = one.sides[i];
            float y = 7.4F + i % 2 * 2.2F;
            Boxes.box(side, out, 17 - r, y - r, 17 - r, 17 + r, y + r, 17 + r, 0, 0, blister, blisterLight);
            if (one.at.near.open) {
                Boxes.box(side, out, 10.7F, 18.7F, 10.7F, 11.9F, 21, 11.9F, 0, 0, BONE, light);
                Boxes.box(side, out, 10.1F, 20.9F, 10.1F, 11.1F, 22.5F, 11.1F, 0, 0, BONE, light);
            }
            if (!one.detailed) continue;
            for (float x : new float[] {4.2F, 10.6F}) {
                Boxes.box(side, out, x, 13, 15.9F, x + 1.2F, 14.6F, 16.95F, 0, 0, BONE, light);
                Boxes.box(side, out, x + 0.3F, 11.9F, 16.05F, x + 0.9F, 13, 16.8F, 0, 0, BONE, light);
            }
            Boxes.box(side, out, 7.4F, 2.1F, 15.9F, 8.6F, 3.4F, 16.95F, 0, 0, BONE, light);
            Boxes.box(side, out, 7.7F, 3.4F, 16.05F, 8.3F, 4.3F, 16.8F, 0, 0, BONE, light);
        }
        if (one.at.near.open && fill > 0) Boxes.box(one.middle, out, 5.8F, PLATE - 0.3F, 5.8F, 10.2F, ICHOR_LOW + (ICHOR_HIGH - ICHOR_LOW) * fill, 10.2F, 0, 0, ARGB.scaleRGB(ICHOR, 0.8F + 0.2F * strong), LightCoordsUtil.FULL_BRIGHT);
    }

    private static void shell(Pose one, VertexConsumer out) {
        if (!one.at.near.open) return;
        float grow = 0.2F * pulse(one.at.beat - STRIPS * DELAY);
        float low = 5.4F - grow, high = 10.6F + grow, top = 21.7F + grow;
        int glass = ARGB.color(0.35F, 0x7DF3FA), light = one.at.near.light;
        // Without a floor: that would lie in the plate.
        Boxes.sides(one.middle, out, low, PLATE, low, high, top, high, 0, 0, glass, light);
        Boxes.quad(one.middle, out, low, top, high, high, top, high, high, top, low, low, top, low, 0, 0, high - low, high - low, 0, 1, 0, glass, light);
    }

    private HarvesterClient() {}
}
