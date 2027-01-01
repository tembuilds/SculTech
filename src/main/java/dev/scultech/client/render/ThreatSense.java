package dev.scultech.client.render;

import dev.scultech.client.render.symbiote.Tendrils;
import dev.scultech.registry.ModAttachments;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/** On which side of a player the nearest hostile within 16 blocks is. Looked up every 5 ticks, eased in between. */
public final class ThreatSense {
    private static final Map<UUID, float[]> SIDES = new HashMap<>(); // {wanted, shown}

    private ThreatSense() {}

    public static float toLeft(Player player) {
        float[] side = SIDES.get(player.getUUID());
        return side == null ? 0F : side[1];
    }

    public static void clear() {
        SIDES.clear();
        Tendrils.clear();
    }

    /** Client tick, players who wear a symbiote or the SculTech suit. Also moves the tendrils that point there. */
    public static void tick(Player player) {
        float[] side = SIDES.computeIfAbsent(player.getUUID(), id -> new float[2]);
        if (player.tickCount % 5 == 0) {
            Mob nearest = null;
            for (Mob mob : Minecraft.getInstance().level.getEntitiesOfClass(Mob.class, player.getBoundingBox().inflate(16), m -> m instanceof Enemy && m.isAlive())) {
                if (nearest == null || mob.distanceToSqr(player) < nearest.distanceToSqr(player)) nearest = mob;
            }
            if (nearest == null) {
                side[0] = 0F;
            } else {
                Vec3 to = nearest.position().subtract(player.position());
                float angle = player.yBodyRot * Mth.DEG_TO_RAD;
                // The body looks along (-sin, cos); its left is (cos, sin).
                side[0] = (float) Math.clamp((to.x * Mth.cos(angle) + to.z * Mth.sin(angle)) / Math.max(0.1, to.horizontalDistance()), -1.0, 1.0);
                if (Math.abs(side[0]) < 0.15F) side[0] = 0.15F; // straight ahead or behind still counts
            }
        }
        side[1] += (side[0] - side[1]) * 0.2F;
        ModAttachments.form(player).worn().ifPresent(worn -> Tendrils.tick(player, worn));
    }
}
