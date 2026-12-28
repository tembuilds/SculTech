package dev.scultech.client.ability;

import dev.scultech.SculTech;
import dev.scultech.ability.DustForm;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.level.material.FogType;
import net.minecraft.world.phys.AABB;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.ExtractBlockOutlineRenderStateEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;

/** What dust sees: the world from inside of blocks, and no block that it could use. */
@EventBusSubscriber(modid = SculTech.MODID, value = Dist.CLIENT)
public final class DustView {
    /** Seconds before the end from which one is warned. */
    public static final int WARNING = 3;

    /** The game leaves out what cannot be seen from outside of a block. That is off meanwhile, and was on before. */
    private static boolean open;

    private static boolean dust() {
        LocalPlayer player = Minecraft.getInstance().player;
        return player != null && DustForm.is(player);
    }

    @SubscribeEvent
    static void tick(ClientTickEvent.Post event) {
        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer player = minecraft.player;
        boolean dust = dust(), inside = dust && BlockPos.betweenClosedStream(AABB.ofSize(player.getEyePosition(), 2, 2, 2)).anyMatch(pos -> player.level().getBlockState(pos).isSolidRender());
        if (inside && !open && minecraft.smartCull) {
            minecraft.smartCull = false;
            open = true;
        } else if (!inside && open) {
            minecraft.smartCull = true;
            open = false;
        }
        if (!dust || minecraft.isPaused()) return;
        int left = Math.round(AbilityEffects.dustLeft(player.getId(), 0F));
        if (left > 0 && left <= WARNING * 20 && left % 20 == 0) AbilityEffects.sound(player.position(), SoundEvents.AMETHYST_BLOCK_CHIME, 1F, 0.6F + 0.2F * (WARNING - left / 20));
    }

    /** Neither strikes nor uses anything. */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    static void click(InputEvent.InteractionKeyMappingTriggered event) {
        if (!dust()) return;
        event.setCanceled(true);
        event.setSwingHand(false);
    }

    @SubscribeEvent
    static void outline(ExtractBlockOutlineRenderStateEvent event) {
        if (dust()) event.setCanceled(true);
    }

    @SubscribeEvent
    static void fog(ViewportEvent.RenderFog event) {
        if (!dust() || event.getType() != FogType.LAVA && event.getType() != FogType.POWDER_SNOW) return;
        event.setNearPlaneDistance(8F);
        event.setFarPlaneDistance(64F);
    }

    private DustView() {}
}
