package dev.scultech.logistics;

import java.util.Arrays;
import java.util.IdentityHashMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * Where a node sits on its block: on the flat piece of the shape that is nearest to the middle of the face, wherever that is.
 * In the space of the node: y points away from the face, 0 is the middle of the block.
 *
 * @param x  middle of the node, in blocks
 * @param y  height of the surface
 * @param x0 how far the flat piece reaches from there, in pixels, to at most 8
 * @param scale of the node, less than 1 on something very thin
 */
public record NodeSurface(float x, float y, float z, float x0, float z0, float x1, float z1, float scale) {
    /** The body of a node is this wide, in pixels. */
    private static final int BODY = 6;
    private static final int N = 16;
    private static final NodeSurface FULL = new NodeSurface(0, 0.5F, 0, -8, -8, 8, 8, 1);

    /** Most blocks give the same shape again and again. The game asks from two threads, so each has its own. */
    private static final ThreadLocal<Map<VoxelShape, NodeSurface[]>> KNOWN = ThreadLocal.withInitial(IdentityHashMap::new);

    public static NodeSurface of(BlockGetter level, BlockPos pos, Direction face) {
        VoxelShape shape = level.getBlockState(pos).getShape(level, pos, CollisionContext.empty());
        Map<VoxelShape, NodeSurface[]> known = KNOWN.get();
        if (known.size() > 512) known.clear(); // some blocks make a new one every time, an opening shulker box for example
        NodeSurface[] faces = known.computeIfAbsent(shape, var -> new NodeSurface[6]);
        if (faces[face.ordinal()] == null) faces[face.ordinal()] = find(shape, face);
        return faces[face.ordinal()];
    }

    /** In the world, for a node on this block. */
    public Vec3 in(BlockPos pos, Direction face) {
        Vector3f at = face.getRotation().transform(new Vector3f(x, y, z));
        return Vec3.atCenterOf(pos).add(at.x, at.y, at.z);
    }

    static NodeSurface find(VoxelShape shape, Direction face) {
        // How high the shape is above each pixel of the face, seen from outside.
        float[][] height = new float[N][N];
        for (float[] row : height) Arrays.fill(row, Float.NEGATIVE_INFINITY);
        Quaternionf turn = face.getRotation().conjugate();
        for (AABB box : shape.toAabbs()) {
            Vector3f a = turn.transform(new Vector3f((float) box.minX - 0.5F, (float) box.minY - 0.5F, (float) box.minZ - 0.5F));
            Vector3f b = turn.transform(new Vector3f((float) box.maxX - 0.5F, (float) box.maxY - 0.5F, (float) box.maxZ - 0.5F));
            float top = Math.max(a.y, b.y);
            for (int i = 0; i < N; i++) {
                float x = (i + 0.5F) / N - 0.5F;
                if (x < Math.min(a.x, b.x) || x > Math.max(a.x, b.x)) continue;
                for (int j = 0; j < N; j++) {
                    float z = (j + 0.5F) / N - 0.5F;
                    if (z >= Math.min(a.z, b.z) && z <= Math.max(a.z, b.z)) height[i][j] = Math.max(height[i][j], top);
                }
            }
        }
        int bestX = -1, bestZ = -1;
        float best = Float.MAX_VALUE;
        for (int i = 0; i < N; i++) for (int j = 0; j < N; j++) {
            if (height[i][j] == Float.NEGATIVE_INFINITY) continue;
            float dx = i - 7.5F, dz = j - 7.5F, away = dx * dx + dz * dz - height[i][j] * 0.1F; // as near: the higher one
            if (away >= best) continue;
            best = away;
            bestX = i;
            bestZ = j;
        }
        if (bestX < 0) return FULL; // nothing there, or nothing that can be touched
        float top = height[bestX][bestZ];
        int x0 = bestX, x1 = bestX + 1, z0 = bestZ, z1 = bestZ + 1;
        for (boolean more = true; more; ) {
            more = false;
            if (x0 > 0 && flat(height, top, x0 - 1, x0, z0, z1)) { x0--; more = true; }
            if (x1 < N && flat(height, top, x1, x1 + 1, z0, z1)) { x1++; more = true; }
            if (z0 > 0 && flat(height, top, x0, x1, z0 - 1, z0)) { z0--; more = true; }
            if (z1 < N && flat(height, top, x0, x1, z1, z1 + 1)) { z1++; more = true; }
        }
        float x = middle(x0, x1), z = middle(z0, z1), scale = Math.clamp(Math.min(x1 - x0, z1 - z0) / (float) BODY, 0.5F, 1F);
        return new NodeSurface((x - 8) / N, top, (z - 8) / N, Math.max(-8, x0 - x), Math.max(-8, z0 - z), Math.min(8, x1 - x), Math.min(8, z1 - z), scale);
    }

    private static boolean flat(float[][] height, float top, int x0, int x1, int z0, int z1) {
        for (int i = x0; i < x1; i++) for (int j = z0; j < z1; j++) if (Math.abs(height[i][j] - top) > 0.001F) return false;
        return true;
    }

    /** As near to the middle of the face as the body has room. */
    private static float middle(int from, int to) {
        return to - from <= BODY ? (from + to) / 2F : Math.clamp(8F, from + BODY / 2F, to - BODY / 2F);
    }
}
