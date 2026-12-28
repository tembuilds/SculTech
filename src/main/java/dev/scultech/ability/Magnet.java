package dev.scultech.ability;

import dev.scultech.ModConfig;
import dev.scultech.SculTech;
import dev.scultech.form.Forms;
import dev.scultech.form.SuitModule;
import java.util.List;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/** Magnet Coil: what lies around flies to the wearer, who then picks it up as always. */
@EventBusSubscriber(modid = SculTech.MODID)
final class Magnet {
    /** Blocks per tick. */
    private static final double SPEED = 0.45;
    private static final int PAID = 10;

    @SubscribeEvent
    static void tick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || player.isShiftKeyDown() || !SuitModule.MAGNET_COIL.works(player)) return;
        double range = ModConfig.SYNCED.magnetRange.get();
        List<Entity> found = player.level().getEntities(player, player.getBoundingBox().inflate(range), thing -> wanted(player, thing) && thing.distanceToSqr(player) <= range * range && player.hasLineOfSight(thing));
        if (found.isEmpty()) return;
        Motion motion = AbilityServer.motion(player);
        long now = player.level().getGameTime();
        if (now >= motion.magnetPaidUntil) {
            if (!Forms.spend(player, PAID * ModConfig.SYNCED.magnetCost.get())) return;
            motion.magnetPaidUntil = now + PAID;
        }
        Vec3 to = player.position().add(0, 0.5, 0);
        for (Entity thing : found) {
            Vec3 way = to.subtract(thing.position());
            thing.setDeltaMovement(way.scale(Math.min(SPEED, way.length()) / Math.max(way.length(), 0.01)));
            thing.needsSync = true;
        }
    }

    private static boolean wanted(ServerPlayer player, Entity thing) {
        if (thing instanceof ExperienceOrb) return true;
        if (!(thing instanceof ItemEntity item) || item.hasPickUpDelay() || item.getOwner() == player) return false;
        if (item.getTarget() != null && !item.getTarget().equals(player.getUUID()) || item.getPersistentData().contains("PreventRemoteMovement")) return false; // agreed on between mods
        Inventory inventory = player.getInventory();
        return inventory.getFreeSlot() >= 0 || inventory.getSlotWithRemainingSpace(item.getItem()) >= 0;
    }

    private Magnet() {}
}
