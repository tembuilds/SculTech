package dev.scultech.client.ability;

import dev.scultech.ModConfig;
import dev.scultech.SculTech;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.util.ARGB;
import net.minecraft.world.phys.AABB;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.common.Tags;

/** What the ore scanner found, seen through the rock by this player only. */
@EventBusSubscriber(modid = SculTech.MODID, value = Dist.CLIENT)
final class OreSight {
    private static final int AMBER = 0xFFB23E, FADE = 20;

    private static final List<BlockPos> ORES = new ArrayList<>();
    private static int left;

    static void show(List<BlockPos> ores) {
        clear();
        ORES.addAll(ores);
        left = 20 * ModConfig.SYNCED.scannerSeconds.get();
    }

    static void clear() {
        ORES.clear();
    }

    /** Lines drawn in a tick stay until the next one. */
    @SubscribeEvent
    static void draw(ClientTickEvent.Pre event) {
        Minecraft minecraft = Minecraft.getInstance();
        if (ORES.isEmpty() || minecraft.level == null || minecraft.isPaused()) return;
        if (left-- <= 0) {
            clear();
            return;
        }
        ORES.removeIf(pos -> !minecraft.level.getBlockState(pos).is(Tags.BlockItems.ORES.block())); // mined
        GizmoStyle style = GizmoStyle.strokeAndFill(ARGB.color(Math.min(1F, left / (float) FADE), AMBER), 2F, ARGB.color(0.12F * Math.min(1F, left / (float) FADE), AMBER));
        for (BlockPos pos : ORES) Gizmos.cuboid(new AABB(pos).deflate(0.06), style).setAlwaysOnTop();
    }

    private OreSight() {}
}
