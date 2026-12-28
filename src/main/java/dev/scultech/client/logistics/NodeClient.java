package dev.scultech.client.logistics;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.scultech.SculTech;
import dev.scultech.client.cradle.Boxes;
import dev.scultech.logistics.ChunkNodes;
import dev.scultech.logistics.Node;
import dev.scultech.logistics.NodeSurface;
import dev.scultech.registry.ModAttachments;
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
import net.minecraft.util.CommonColors;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.util.context.ContextKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.ExtractLevelRenderStateEvent;
import net.neoforged.neoforge.client.event.SubmitCustomGeometryEvent;
import net.neoforged.neoforge.common.NeoForge;

/**
 * How nodes look in the world. Once per tick the nodes near the camera are looked up from the few chunks around it, which costs one map lookup per
 * chunk and can never be out of date. A frame only walks through that list.
 */
public final class NodeClient {
    private static final int RANGE = 64;
    /** From here on the small boxes are about a pixel wide and are left out: they are almost three quarters of all corners. */
    private static final int DETAIL = 24;
    private static final RenderType SKIN = RenderTypes.entityCutout(SculTech.id("textures/entity/node/skin.png"));
    private static final RenderType ROOTS = RenderTypes.entityCutout(SculTech.id("textures/entity/node/roots.png"));
    private static final RenderType BULB = RenderTypes.entityCutout(SculTech.id("textures/entity/node/bulb.png"));
    private static final RenderType VEINS = RenderTypes.entityTranslucentEmissive(SculTech.id("textures/entity/node/veins.png"));
    private static final int BONE = 0xFFC9BFA3;

    /** @param at the middle of the growth on the surface of the block */
    private record Near(Vec3 at, Direction face, NodeSurface surface, int colour, boolean active, int light, int seed, AABB box) {}
    /** @param body the same, smaller on something thin */
    private record Placed(PoseStack.Pose pose, PoseStack.Pose body, Near node, float pulse, boolean detailed) {}
    private record Drawn(List<Near> nodes, float time) {}

    private static final ContextKey<Drawn> KEY = new ContextKey<>(SculTech.id("sculk_nodes"));
    private static List<Near> near = List.of();

    public static void register(IEventBus modBus) {
        NeoForge.EVENT_BUS.addListener(NodeClient::tick);
        NeoForge.EVENT_BUS.addListener(NodeClient::extract);
        NeoForge.EVENT_BUS.addListener(NodeClient::submit);
    }

    private static void tick(ClientTickEvent.Post event) {
        ClientLevel level = Minecraft.getInstance().level;
        Entity camera = Minecraft.getInstance().getCameraEntity();
        if (level == null || camera == null) {
            near = List.of();
            return;
        }
        List<Near> found = new ArrayList<>();
        int x = camera.blockPosition().getX() >> 4, z = camera.blockPosition().getZ() >> 4, chunks = RANGE >> 4;
        for (int cx = x - chunks; cx <= x + chunks; cx++) {
            for (int cz = z - chunks; cz <= z + chunks; cz++) {
                LevelChunk chunk = level.getChunkSource().getChunkNow(cx, cz);
                ChunkNodes nodes = chunk == null ? null : chunk.getExistingDataOrNull(ModAttachments.NODES);
                if (nodes == null) continue;
                for (Node node : nodes.all()) if (node.pos().closerToCenterThan(camera.position(), RANGE)) found.add(look(level, node));
            }
        }
        near = found;
    }

    private static Near look(ClientLevel level, Node node) {
        BlockPos pos = node.pos();
        Direction face = node.face();
        NodeSurface surface = NodeSurface.of(level, pos, face); // every tick, so a block that changes its shape takes the node along
        Vec3 at = surface.in(pos, face);
        return new Near(at, face, surface, ARGB.opaque(CommonColors.TEXTURE_TINT_COLORS.pick(node.colour())), node.active(), LightCoordsUtil.getLightCoords(level, pos.relative(face)),
                (int) Math.floorMod(pos.asLong() * 31 + face.ordinal(), 64L), new AABB(at, at).inflate(0.5));
    }

    private static void extract(ExtractLevelRenderStateEvent event) {
        if (near.isEmpty()) return;
        List<Near> seen = near.stream().filter(node -> event.getFrustum().isVisible(node.box)).toList();
        if (!seen.isEmpty()) event.getRenderState().setRenderData(KEY, new Drawn(seen, event.getLevel().getGameTime() % 24_000 + event.getDeltaTracker().getGameTimeDeltaPartialTick(false)));
    }

    private static void submit(SubmitCustomGeometryEvent event) {
        Drawn drawn = event.getLevelRenderState().getRenderData(KEY);
        if (drawn == null) return;
        Vec3 camera = event.getLevelRenderState().cameraRenderState.pos;
        PoseStack stack = event.getPoseStack();
        List<Placed> all = new ArrayList<>(drawn.nodes.size());
        for (Near node : drawn.nodes) {
            stack.pushPose();
            stack.translate(node.at.subtract(camera));
            stack.rotate(node.face.getRotation());
            PoseStack.Pose flat = stack.last().copy();
            stack.scale(node.surface.scale(), node.surface.scale(), node.surface.scale());
            all.add(new Placed(flat, stack.last().copy(), node, node.active ? 0.5F + 0.5F * Mth.sin(drawn.time * 0.11F + node.seed) : 0F, node.at.closerThan(camera, DETAIL)));
            stack.popPose();
        }
        SubmitNodeCollector collector = event.getSubmitNodeCollector();
        // Machines have trims of up to 0.2 pixels on the faces nodes sit on: nothing may lie in one plane with them.
        collector.submitCustomGeometry(stack, ROOTS, (pose, out) -> all.forEach(node -> flat(node, out, 0.3F, -1, node.node.light)));
        collector.submitCustomGeometry(stack, SKIN, (pose, out) -> all.forEach(node -> body(node, out)));
        collector.submitCustomGeometry(stack, BULB, (pose, out) -> all.forEach(node -> bulb(node, out)));
        collector.submitCustomGeometry(stack, VEINS, (pose, out) -> all.forEach(node -> {
            if (node.node.active) flat(node, out, 0.4F, ARGB.color(0.35F + 0.6F * node.pulse, glow(node.node.colour)), LightCoordsUtil.FULL_BRIGHT);
        }));
    }

    // ---- the shape. Pixels, y points away from the face.

    private static void flat(Placed node, VertexConsumer out, float y, int colour, int light) {
        // Cut off where the surface ends.
        NodeSurface s = node.node.surface;
        Boxes.quad(node.pose, out, s.x0(), y, s.z1(), s.x1(), y, s.z1(), s.x1(), y, s.z0(), s.x0(), y, s.z0(), 8 + s.x0(), 8 + s.z0(), s.x1() - s.x0(), s.z1() - s.z0(), 0, 1, 0, colour, light);
    }

    private static void body(Placed node, VertexConsumer out) {
        int light = node.node.light, u = node.node.seed;
        Boxes.box(node.body, out, -3, 0.1F, -2, 3, 1.3F, 2, u, 0, -1, light);
        if (!node.detailed) return;
        Boxes.box(node.body, out, -2, 0.2F, -3, 2, 1.2F, 3, u, 5, -1, light);
        Boxes.box(node.body, out, -1.9F, 1, -1.9F, 1.9F, 1.8F, 1.9F, u, 9, -1, light);
    }

    private static void bulb(Placed node, VertexConsumer out) {
        int light = node.node.light, colour = glow(node.node.colour);
        float r = 1.25F + 0.12F * node.pulse;
        if (node.node.active) Boxes.box(node.body, out, -r, 1.5F, -r, r, 2.75F + 0.15F * node.pulse, r, 0, 0, ARGB.scaleRGB(colour, 0.75F + 0.25F * node.pulse), LightCoordsUtil.FULL_BRIGHT);
        else Boxes.box(node.body, out, -r, 1.5F, -r, r, 2.75F, r, 0, 0, ARGB.scaleRGB(colour, 0.4F), light);
        if (!node.detailed) return;
        // Four teeth of bone hold it.
        for (int x = -1; x <= 1; x += 2) {
            for (int z = -1; z <= 1; z += 2) Boxes.box(node.body, out, x * 1.9F - 0.4F, 1, z * 1.9F - 0.4F, x * 1.9F + 0.4F, 2.9F, z * 1.9F + 0.4F, 8, 0, BONE, light);
        }
    }

    /** Even black has to glow a little. */
    private static int glow(int colour) {
        return ARGB.srgbLerp(0.15F, colour, -1);
    }

    private NodeClient() {}
}
